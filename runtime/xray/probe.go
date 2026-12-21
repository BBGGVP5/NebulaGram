package xray

import (
	"context"
	"crypto/rand"
	"encoding/hex"
	"errors"
	"net"
	"net/http"
	"net/url"
	"sync"
	"time"

	"github.com/nebulagram/nebulagram/core/model"
	"github.com/xtls/xray-core/app/outbound"
	"github.com/xtls/xray-core/common"
	"github.com/xtls/xray-core/common/buf"
	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/common/net/cnc"
	"github.com/xtls/xray-core/common/pipe"
	"github.com/xtls/xray-core/common/session"
	xcore "github.com/xtls/xray-core/core"
	xruntime "github.com/xtls/xray-core/core/runtime"
	"github.com/xtls/xray-core/infra/conf"
)

// One coordinator covers every factory instance: Xray's DNS/system dialer are
// process globals. Connector transitions take priority over temporary probes.
var runtimeOwner = struct {
	lifecycle sync.Mutex
	mu        sync.Mutex
	active    *instance
	probe     *probeLease
	changing  bool
	changed   chan struct{}
	slot      chan struct{}
}{slot: make(chan struct{}, 1)}

type probeLease struct {
	server    *xcore.Instance
	temporary bool
	cancel    context.CancelFunc
	done      chan struct{}
}

// Returns with mu and lifecycle held. Never wait for cleanup while holding mu.
func beginTransition() {
	runtimeOwner.lifecycle.Lock()
	runtimeOwner.mu.Lock()
	runtimeOwner.changing = true
	runtimeOwner.changed = make(chan struct{})
	lease := runtimeOwner.probe
	if lease != nil {
		lease.cancel()
	}
	runtimeOwner.mu.Unlock()
	if lease != nil {
		<-lease.done
	}
	runtimeOwner.mu.Lock()
}

func endTransition() {
	runtimeOwner.changing = false
	close(runtimeOwner.changed)
	runtimeOwner.mu.Unlock()
	runtimeOwner.lifecycle.Unlock()
}

func borrowProbe(ctx context.Context, cancel context.CancelFunc) (*probeLease, error) {
	for {
		select {
		case runtimeOwner.slot <- struct{}{}:
		case <-ctx.Done():
			return nil, ctx.Err()
		}
		runtimeOwner.mu.Lock()
		if runtimeOwner.changing {
			changed := runtimeOwner.changed
			runtimeOwner.mu.Unlock()
			<-runtimeOwner.slot
			select {
			case <-changed:
				continue
			case <-ctx.Done():
				return nil, ctx.Err()
			}
		}
		if ctx.Err() != nil {
			runtimeOwner.mu.Unlock()
			<-runtimeOwner.slot
			return nil, ctx.Err()
		}
		lease := &probeLease{cancel: cancel, done: make(chan struct{})}
		runtimeOwner.probe = lease
		var err error
		if runtimeOwner.active != nil {
			lease.server = runtimeOwner.active.server
		} else {
			// No listeners, no routes, no user environment. This instance only
			// supplies pinned protocol features while the connector is stopped.
			var config *xcore.Config
			config, err = (&conf.Config{LogConfig: &conf.LogConfig{LogLevel: "none"}}).Build()
			if err == nil {
				lease.server, err = xcore.New(config)
			}
			lease.temporary = true
			if err == nil {
				err = lease.server.Start()
			}
		}
		runtimeOwner.mu.Unlock()
		if err != nil || lease.server == nil {
			lease.release()
			return nil, errors.New("NIMBO_SETUP")
		}
		return lease, nil
	}
}

func (lease *probeLease) release() {
	lease.cancel()
	if lease.temporary && lease.server != nil {
		_ = lease.server.Close()
	}
	runtimeOwner.mu.Lock()
	runtimeOwner.probe = nil
	close(lease.done)
	runtimeOwner.mu.Unlock()
	<-runtimeOwner.slot
}

// Nimbo measures raw GET-to-headers latency through exactly this server. A
// private handler borrows the live core but is NEVER registered in its outbound
// manager: live balancers cannot select it and the manager's tag cache is not
// mutated. No active proxy/route/stats selection is replaced.
func Nimbo(ctx context.Context, server model.Server, target string, timeout time.Duration) (int, error) {
	if timeout <= 0 {
		timeout = 5 * time.Second
	}
	if timeout > time.Minute {
		timeout = time.Minute
	}
	ctx, cancel := context.WithTimeout(ctx, timeout)
	defer cancel()
	if tags, balanced := probeMembers(server); balanced {
		if len(tags) == 0 {
			return -1, errors.New("NIMBO_AMBIGUOUS_ROUTE")
		}
		// Race a bounded sample under one deadline. Each probe owns a separate
		// handler. Wait for cancellation cleanup before releasing the caller.
		results := make(chan int, len(tags))
		for _, member := range tags {
			node := server
			node.ConfigTag = member
			go func() {
				ms, err := Nimbo(ctx, node, target, timeout)
				if err != nil {
					ms = -1
				}
				results <- ms
			}()
		}
		best := -1
		for range tags {
			if ms := <-results; ms >= 0 && best < 0 {
				best = ms
				cancel()
			}
		}
		if best < 0 {
			return -1, errors.New("NIMBO_NO_RESPONSIVE_MEMBER")
		}
		return best, nil
	}
	u, err := url.ParseRequestURI(target)
	if err != nil || u.Hostname() == "" || u.User != nil || u.Fragment != "" || (u.Scheme != "http" && u.Scheme != "https") || len(target) > 4096 {
		return -1, errors.New("NIMBO_URL")
	}
	var random [16]byte
	if _, err := rand.Read(random[:]); err != nil {
		return -1, errors.New("NIMBO_ID")
	}
	tag := "__nimbo_" + hex.EncodeToString(random[:])
	out, err := probeOutbound(server, tag)
	if err != nil {
		return -1, err
	}
	// Outbound.Build does not load a root Config or mutate process environment.
	config, err := out.Build()
	if err != nil {
		return -1, errors.New("NIMBO_CONFIG")
	}
	lease, err := borrowProbe(ctx, cancel)
	if err != nil {
		return -1, err
	}
	defer lease.release()
	if ctx.Err() != nil {
		return -1, ctx.Err()
	}
	ctx = xruntime.ContextWithInstance(ctx, lease.server)
	physical := newProbeDials(ctx)
	defer physical.close()
	stopDials := context.AfterFunc(ctx, physical.interrupt)
	defer stopDials()
	handler, err := newProbeHandler(ctx, config, physical)
	if err != nil {
		return -1, errors.New("NIMBO_HANDLER")
	}
	defer handler.Close()
	if err := handler.Start(); err != nil {
		return -1, errors.New("NIMBO_HANDLER")
	}
	return requestThroughHandler(ctx, handler, physical, target, tag)
}

type probeConnections struct {
	sync.Mutex
	closed      bool
	connections []net.Conn
	workers     sync.WaitGroup
}

func (p *probeConnections) close() {
	p.Lock()
	defer p.Unlock()
	p.closed = true
	for _, c := range p.connections {
		_ = c.Close()
	}
	p.connections = nil
}

func requestThroughHandler(ctx context.Context, handler outbound.Handler, physical *probeDials, target, tag string) (int, error) {
	ctx, cancel := context.WithCancel(ctx)
	defer cancel()
	connections := &probeConnections{}
	defer func() { cancel(); connections.close(); physical.interrupt(); connections.workers.Wait() }()
	stop := context.AfterFunc(ctx, connections.close)
	defer stop()
	tr := &http.Transport{DisableKeepAlives: true, MaxResponseHeaderBytes: 32 * 1024,
		DialContext: func(_ context.Context, network, address string) (net.Conn, error) {
			if network != "tcp" && network != "tcp4" && network != "tcp6" {
				return nil, errors.New("NIMBO_NETWORK")
			}
			destination, err := xnet.ParseDestination("tcp:" + address)
			if err != nil {
				return nil, err
			}
			connections.Lock()
			defer connections.Unlock()
			if connections.closed || ctx.Err() != nil {
				return nil, context.Canceled
			}
			upReader, upWriter := pipe.New(pipe.WithSizeLimit(64 * 1024))
			downReader, downWriter := pipe.New(pipe.WithSizeLimit(64 * 1024))
			conn := cnc.NewConnection(cnc.ConnectionInputMulti(upWriter), cnc.ConnectionOutputMulti(downReader))
			connections.connections = append(connections.connections, conn)
			streamCtx := session.ContextWithOutbounds(ctx, []*session.Outbound{{Target: destination, OriginalTarget: destination, Tag: tag}})
			streamCtx = session.ContextWithContent(streamCtx, new(session.Content))
			connections.workers.Add(1)
			go func() {
				defer connections.workers.Done()
				// Native multiplex may finish writing asynchronously; interrupt
				// only on panic, not a normal return.
				defer func() {
					if recover() != nil {
						common.Interrupt(upReader)
						common.Interrupt(downWriter)
					}
				}()
				handler.Dispatch(streamCtx, &buf.Link{Reader: upReader, Writer: downWriter})
			}()
			return conn, nil
		}}
	defer tr.CloseIdleConnections()
	client := &http.Client{Transport: tr, CheckRedirect: func(*http.Request, []*http.Request) error { return http.ErrUseLastResponse }}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, target, nil)
	if err != nil {
		return -1, errors.New("NIMBO_URL")
	}
	req.Header.Set("User-Agent", "NebulaLink-Nimbo/1")
	started := time.Now()
	response, err := client.Do(req)
	elapsed := int(time.Since(started).Milliseconds())
	if err != nil {
		return -1, errors.New("NIMBO_NETWORK")
	}
	defer response.Body.Close()
	if response.StatusCode < 200 || response.StatusCode >= 300 {
		return -1, errors.New("NIMBO_HTTP_STATUS")
	}
	return elapsed, nil
}
