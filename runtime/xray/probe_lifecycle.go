package xray

import (
	"context"
	"errors"
	"sync"

	"github.com/xtls/xray-core/app/outbound"
	"github.com/xtls/xray-core/app/policy"
	newoutbound "github.com/xtls/xray-core/app/proxyman/outbound"
	"github.com/xtls/xray-core/app/stats"
	"github.com/xtls/xray-core/common"
	"github.com/xtls/xray-core/common/buf"
	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/serial"
	"github.com/xtls/xray-core/common/session"
	xcore "github.com/xtls/xray-core/core"
	"github.com/xtls/xray-core/proxy"
	"github.com/xtls/xray-core/transport/internet"
	"github.com/xtls/xray-core/transport/internet/stat"
	"google.golang.org/protobuf/proto"
)

// Xray's creator registry explicitly supports wrapping a creator before starting
// instances. We only capture the existing stats manager of our managed instance
// while its initial handlers are built. No handlers, settings or counters are
// changed, and callers without our context use the original creator unchanged.
type statsCaptureKey struct{}
type statsCapture struct {
	mu      sync.Mutex
	manager *stats.Instance
	sealed  bool
}

func (c *statsCapture) take() *stats.Instance {
	c.mu.Lock()
	defer c.mu.Unlock()
	c.sealed = true
	return c.manager
}

func init() {
	for name, registered := range xcore.ProxyOutbounds {
		build := registered.Build
		registered.Build = func(ctx context.Context, config proto.Message, deps proxy.Dependencies) (proxy.Outbound, error) {
			if capture, ok := ctx.Value(statsCaptureKey{}).(*statsCapture); ok {
				capture.mu.Lock()
				if !capture.sealed {
					capture.manager = deps.Stats
				}
				capture.mu.Unlock()
			}
			return build(ctx, config, deps)
		}
		xcore.ProxyOutbounds[name] = registered
	}
}

// A probe owns its ordinary sockets and native VLESS/VMess multiplex carriers.
// Close them before releasing the Xray lease. Dial calls already in progress
// may finish concurrently; a late socket is closed before it can escape.
type probeDials struct {
	mu      sync.Mutex
	closed  bool
	conns   []stat.Connection
	pending sync.WaitGroup
	once    sync.Once
	scope   context.Context
	cancel  context.CancelFunc
}

func newProbeDials(ctx context.Context) *probeDials {
	scope, cancel := context.WithCancel(ctx)
	return &probeDials{scope: scope, cancel: cancel}
}

func (d *probeDials) dial(ctx context.Context, next internet.Dialer, dest xnet.Destination) (stat.Connection, error) {
	d.mu.Lock()
	if d.closed {
		d.mu.Unlock()
		return nil, context.Canceled
	}
	d.pending.Add(1)
	d.mu.Unlock()
	defer d.pending.Done()
	var release func()
	if d.scope != nil {
		callCtx, cancel := context.WithCancel(ctx)
		stop := context.AfterFunc(d.scope, cancel)
		release = func() { stop(); cancel() }
		ctx = callCtx
	}
	conn, err := next.Dial(ctx, dest)
	// Some transports derive their connection lifetime from the dial context.
	// Do not cancel a successful dial until the actual probe is finished.
	if (conn == nil || err != nil) && release != nil {
		release()
	}
	if conn == nil {
		return nil, err
	}
	d.mu.Lock()
	if d.closed {
		d.mu.Unlock()
		_ = conn.Close()
		return nil, context.Canceled
	}
	d.conns = append(d.conns, conn)
	d.mu.Unlock()
	return conn, err
}

func (d *probeDials) interrupt() {
	d.once.Do(func() {
		if d.cancel != nil {
			d.cancel()
		}
		d.mu.Lock()
		d.closed = true
		conns := d.conns
		d.conns = nil
		d.mu.Unlock()
		for _, conn := range conns {
			_ = conn.Close()
		}
	})
}

func (d *probeDials) close() {
	d.interrupt()
	d.pending.Wait()
}

type trackedProbeHandler struct {
	outbound.Handler
	internet.Dialer
	dials *probeDials
}

func (h *trackedProbeHandler) Dial(ctx context.Context, dest xnet.Destination) (stat.Connection, error) {
	return h.dials.dial(ctx, h.Dialer, dest)
}

type trackedProbeProxy struct {
	proxy.Outbound
	dialer internet.Dialer
}

func (p *trackedProbeProxy) Process(ctx context.Context, link *buf.Link, _ internet.Dialer) error {
	return p.Outbound.Process(ctx, link, p.dialer)
}

func (p *trackedProbeProxy) Close() error { return common.Close(p.Outbound) }

func newProbeHandler(ctx context.Context, active *xcore.Instance, config *xcore.OutboundHandlerConfig, dials *probeDials) (outbound.Handler, error) {
	// Keep diagnostics outside the actual manager and its statistics. The
	// production DNS/outbound references still serve Xray's selected transport.
	deps := proxy.Dependencies{Policy: new(policy.Instance), Stats: new(stats.Instance),
		DNS: active.DNS(), Outbound: active.OutboundManager(), Router: active.Router()}
	return newoutbound.NewHandler(ctx, config, deps, func(ctx context.Context, settings *serial.TypedMessage, deps proxy.Dependencies) (proxy.Outbound, proto.Message, error) {
		handler := session.FullHandlerFromContext(ctx)
		next, ok := handler.(internet.Dialer) // installed by NewHandler before invoking CreateProxy
		if !ok {
			return nil, nil, errors.New("Xray probe outbound cannot dial")
		}
		owned := &trackedProbeHandler{Handler: handler, Dialer: next, dials: dials}
		p, decoded, err := xcore.NewOutboundProxy(session.ContextWithFullHandler(ctx, owned), settings, deps)
		if err != nil {
			return nil, nil, err
		}
		return &trackedProbeProxy{Outbound: p, dialer: owned}, decoded, nil
	})
}
