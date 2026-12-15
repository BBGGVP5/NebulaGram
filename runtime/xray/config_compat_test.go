package xray

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"net"
	"testing"
	"time"

	xnet "github.com/xtls/xray-core/common/net"
	"github.com/xtls/xray-core/infra/conf"
	"github.com/xtls/xray-core/transport/internet"
	"github.com/xtls/xray-core/transport/internet/stat"
)

func TestUpgradeLegacyOutbounds(t *testing.T) {
	id := "00000000-0000-0000-0000-000000000001"
	for _, tc := range []struct{ proto, settings, secretKey, value string }{
		{"vless", fmt.Sprintf("{\"vnext\":[{\"address\":\"example.invalid\",\"port\":443,\"users\":[{\"id\":%q,\"encryption\":\"none\"}]}]}", id), "id", id},
		{"vmess", fmt.Sprintf("{\"vnext\":[{\"address\":\"example.invalid\",\"port\":443,\"users\":[{\"id\":%q,\"alterId\":0,\"security\":\"auto\"}]}]}", id), "id", id},
		{"trojan", "{\"servers\":[{\"address\":\"example.invalid\",\"port\":443,\"password\":\"synthetic-only\"}]}", "password", "synthetic-only"},
		{"shadowsocks", "{\"servers\":[{\"address\":\"example.invalid\",\"port\":443,\"method\":\"aes-128-gcm\",\"password\":\"synthetic-only\"}]}", "password", "synthetic-only"},
		{"http", "{\"servers\":[{\"address\":\"example.invalid\",\"port\":443,\"users\":[{\"user\":\"test\",\"pass\":\"synthetic-only\"}]}]}", "pass", "synthetic-only"},
		{"socks", "{\"servers\":[{\"address\":\"example.invalid\",\"port\":443,\"users\":[{\"user\":\"test\",\"pass\":\"synthetic-only\"}]}]}", "pass", "synthetic-only"},
	} {
		t.Run(tc.proto, func(t *testing.T) {
			raw := fmt.Sprintf("{\"tag\":\"selected\",\"protocol\":%q,\"settings\":%s}", tc.proto, tc.settings)
			migrated, err := normalizeXrayOutbound(json.RawMessage(raw))
			if err != nil {
				t.Fatal(err)
			}
			var out conf.OutboundDetourConfig
			if err = json.Unmarshal(migrated, &out); err != nil || out.Tag != "selected" {
				t.Fatalf("config lost: %v", err)
			}
			var settings map[string]any
			if err := json.Unmarshal(*out.Settings, &settings); err != nil {
				t.Fatal(err)
			}
			if settings["address"] != "example.invalid" || settings["port"] != float64(443) ||
				settings[tc.secretKey] != tc.value || settings["multiplex"] != nil {
				t.Fatal("address, port or credentials changed, or multiplex was enabled by default")
			}
			if _, err := out.Build(); err != nil {
				t.Fatal(err)
			}
		})
	}
}

func TestUpgradeLegacyMuxConservatively(t *testing.T) {
	const outbound = "{\"protocol\":\"vless\",\"settings\":{\"address\":\"example.invalid\",\"port\":443,"
	const id = "\"id\":\"00000000-0000-0000-0000-000000000001\",\"encryption\":\"none\""
	for _, tc := range []struct {
		mux, explicit    string
		wantTCP, wantUDP int
		wantErr          bool
	}{
		{",\"mux\":{\"enabled\":true}", "", 8, 0, false},
		{",\"mux\":{\"enabled\":true,\"concurrency\":4,\"xudpConcurrency\":6}", "", 4, 6, false},
		{",\"mux\":{\"enabled\":false}", "", 0, 0, false},
		{",\"mux\":{\"enabled\":true,\"concurrency\":4,\"xudpConcurrency\":-1}", "", 0, 0, true},
		{",\"mux\":{\"enabled\":true,\"concurrency\":4}", ",\"multiplex\":{\"maxInnerConns\":9}", 9, 0, false},
	} {
		raw := json.RawMessage(outbound + id + tc.explicit + "}" + tc.mux + "}")
		migrated, err := normalizeXrayOutbound(raw)
		if (err != nil) != tc.wantErr {
			t.Fatalf("%s: wrong error %v", tc.mux, err)
		}
		if err != nil {
			continue
		}
		var result struct {
			Mux      *json.RawMessage
			Settings struct {
				Multiplex struct{ MaxInnerConns, XudpMaxInnerConns int }
			}
		}
		if err := json.Unmarshal(migrated, &result); err != nil {
			t.Fatal(err)
		}
		got := result.Settings.Multiplex
		if result.Mux != nil || got.MaxInnerConns != tc.wantTCP || got.XudpMaxInnerConns != tc.wantUDP {
			t.Fatalf("wrong migration: %+v", got)
		}
	}
	for _, raw := range []json.RawMessage{
		json.RawMessage("{\"protocol\":\"vless\",\"settings\":{\"vnext\":[{},{}]}}"),
		json.RawMessage("{\"protocol\":\"http\",\"settings\":{\"servers\":[{\"users\":[{},{}]}]}}"),
		json.RawMessage("{\"protocol\":\"trojan\",\"settings\":{},\"mux\":{\"enabled\":true}}"),
	} {
		if _, err := normalizeXrayOutbound(raw); err == nil {
			t.Fatalf("ambiguity accepted: %s", raw)
		}
	}
	for _, tc := range []struct {
		raw  json.RawMessage
		want error
	}{
		{json.RawMessage(outbound + id + "},\"mux\":{\"enabled\":true,\"concurrency\":4,\"xudpConcurrency\":-1}}"), errLegacyMuxUDP},
		{json.RawMessage(outbound + id + "},\"mux\":{\"enabled\":true,\"concurrency\":-1}}"), errLegacyMuxUDP},
		{json.RawMessage("{\"protocol\":\"trojan\",\"settings\":{},\"mux\":{\"enabled\":true}}"), errLegacyMuxProtocol},
	} {
		if _, err := normalizeXrayOutbound(tc.raw); !errors.Is(err, tc.want) {
			t.Fatalf("unsupported legacy mux did not return the specific migration error: %v", err)
		}
	}
	migrated, err := normalizeXrayOutbound(json.RawMessage(outbound + id + ",\"vnext\":[{},{}]}}"))
	if err != nil || len(migrated) == 0 {
		t.Fatalf("previously selected flat endpoint not preserved: %v", err)
	}
	if _, err := normalizeXrayConfig([]byte("{// fixture\n\"outbounds\":[]}")); err != nil {
		t.Fatalf("commented native config rejected: %v", err)
	}
}

type delayedProbeDialer struct {
	internet.Dialer
	began, release chan struct{}
	conn           net.Conn
}

func (d *delayedProbeDialer) Dial(context.Context, xnet.Destination) (stat.Connection, error) {
	close(d.began)
	<-d.release
	return d.conn, nil
}

func TestProbeDialShutdownJoinsAndClosesLateSocket(t *testing.T) {
	probe := &probeDials{}
	a, b := net.Pipe()
	defer a.Close()
	defer b.Close()
	next := &delayedProbeDialer{began: make(chan struct{}), release: make(chan struct{}), conn: a}
	errs := make(chan error, 1)
	go func() {
		_, err := probe.dial(context.Background(), next, xnet.Destination{})
		errs <- err
	}()
	<-next.began
	probe.interrupt()
	done := make(chan struct{})
	go func() { probe.close(); close(done) }()
	select {
	case <-done:
		t.Fatal("probe closed before joining in-flight dial")
	case <-time.After(10 * time.Millisecond):
	}
	close(next.release)
	if err := <-errs; !errors.Is(err, context.Canceled) {
		t.Fatalf("late socket escaped: %v", err)
	}
	select {
	case <-done:
	case <-time.After(time.Second):
		t.Fatal("probe failed to join")
	}
	if err := b.SetWriteDeadline(time.Now().Add(time.Second)); err == nil {
		if _, err := b.Write([]byte("test")); err == nil {
			t.Fatal("late socket left open")
		}
	}
}
