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
	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/serial"
	xcore "github.com/xtls/xray-core/core"
	"github.com/xtls/xray-core/proxy"
	"github.com/xtls/xray-core/transport/internet"
	"github.com/xtls/xray-core/transport/internet/stat"
	"google.golang.org/protobuf/proto"
)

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

type probeTransport struct {
	internet.Dialer
	dials *probeDials
}

func (t *probeTransport) Dial(ctx context.Context, dest xnet.Destination) (stat.Connection, error) {
	return t.dials.dial(ctx, t.Dialer, dest)
}

func (t *probeTransport) Close() error {
	t.dials.interrupt()
	return common.Close(t.Dialer)
}

func newProbeHandler(ctx context.Context, config *xcore.OutboundHandlerConfig, dials *probeDials) (outbound.Handler, error) {
	// Use the leased instance for DNS and routing, but keep probe counters and
	// sockets private. Install tracking before the proxy can start any carriers.
	return newoutbound.NewHandler(ctx, config, new(policy.Instance), new(stats.Instance), func(ctx context.Context, settings *serial.TypedMessage) (proxy.Outbound, proto.Message, error) {
		handler := newoutbound.FromContext(ctx)
		if handler == nil || handler.Transport == nil {
			return nil, nil, errors.New("Xray probe outbound cannot dial")
		}
		handler.Transport = &probeTransport{Dialer: handler.Transport, dials: dials}
		return xcore.NewOutboundProxy(ctx, settings)
	})
}
