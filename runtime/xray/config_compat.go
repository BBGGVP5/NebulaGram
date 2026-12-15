package xray

import (
	"bytes"
	"encoding/json"
	"errors"

	jsonreader "github.com/xtls/xray-core/infra/conf/json"
)

type jsonObject map[string]json.RawMessage

var (
	errLegacyOutbound    = errors.New("unsupported or ambiguous legacy outbound configuration")
	errLegacyMuxProtocol = errors.New("legacy mux is not supported on this protocol; ask the provider for a profile for the new Xray or keep the previous core")
	errLegacyMuxUDP      = errors.New("legacy mux UDP rules cannot be preserved by this Xray; ask the provider for an equivalent profile or keep the previous core")
)

// Adapt only the old single-endpoint shapes our app emits or imports. Keep the
// portable config builder and stored subscription JSON unchanged. A profile
// with several legacy endpoints or credentials cannot be collapsed faithfully.
func normalizeXrayConfig(input []byte) ([]byte, error) {
	var root jsonObject
	dec := json.NewDecoder(&jsonreader.Reader{Reader: bytes.NewReader(input)})
	if err := dec.Decode(&root); err != nil {
		return nil, err
	}
	if raw := root["outbounds"]; raw != nil {
		var outbounds []json.RawMessage
		if err := json.Unmarshal(raw, &outbounds); err != nil {
			return nil, err
		}
		for i, raw := range outbounds {
			normalized, err := normalizeXrayOutbound(raw)
			if err != nil {
				return nil, err
			}
			outbounds[i] = normalized
		}
		var err error
		root["outbounds"], err = json.Marshal(outbounds)
		if err != nil {
			return nil, err
		}
	}
	return json.Marshal(root)
}

func normalizeXrayOutbound(raw json.RawMessage) (json.RawMessage, error) {
	var out jsonObject
	if json.Unmarshal(raw, &out) != nil || out == nil {
		return nil, errLegacyOutbound
	}
	var protocol string
	if json.Unmarshal(out["protocol"], &protocol) != nil {
		return raw, nil
	}
	var nested string
	switch protocol {
	case "vless", "vmess":
		nested = "vnext"
	case "trojan", "shadowsocks", "socks", "http":
		nested = "servers"
	}
	if nested == "" && out["mux"] == nil {
		return raw, nil
	}
	settings := make(jsonObject)
	if existing := out["settings"]; existing != nil &&
		(json.Unmarshal(existing, &settings) != nil || settings == nil) {
		return nil, errLegacyOutbound
	}
	if legacy := settings[nested]; nested != "" && legacy != nil && settings["address"] != nil && string(settings["address"]) != "null" {
		// Incumbent readers explicitly preferred a flat address over the
		// legacy list. Leave that endpoint untouched, dropping only the
		// previously unused spelling that this upstream now rejects.
		delete(settings, nested)
	}
	if legacy := settings[nested]; nested != "" && legacy != nil {
		var list []jsonObject
		if json.Unmarshal(legacy, &list) != nil || len(list) != 1 || list[0] == nil {
			return nil, errLegacyOutbound
		}
		endpoint := list[0]
		delete(settings, nested)
		if credentials := endpoint["users"]; credentials != nil {
			var users []jsonObject
			if json.Unmarshal(credentials, &users) != nil || len(users) > 1 {
				return nil, errLegacyOutbound
			}
			delete(endpoint, "users")
			if len(users) == 1 && (users[0] == nil || !mergeJSON(endpoint, users[0])) {
				return nil, errLegacyOutbound
			}
		}
		if (protocol == "vless" || protocol == "vmess") && endpoint["id"] == nil {
			return nil, errLegacyOutbound
		}
		if protocol == "vmess" && endpoint["alterId"] != nil {
			var oldID int
			if json.Unmarshal(endpoint["alterId"], &oldID) != nil || oldID != 0 {
				return nil, errLegacyOutbound
			}
			delete(endpoint, "alterId")
		}
		if !mergeJSON(settings, endpoint) {
			return nil, errLegacyOutbound
		}
	}
	if protocol == "trojan" && settings["flow"] != nil {
		var flow string
		if json.Unmarshal(settings["flow"], &flow) != nil || flow != "" {
			return nil, errLegacyOutbound // incumbent already rejected Trojan flow
		}
	}
	if old := out["mux"]; old != nil {
		var mux struct {
			Enabled         bool   `json:"enabled"`
			Concurrency     int16  `json:"concurrency"`
			XudpConcurrency int16  `json:"xudpConcurrency"`
			UDP443          string `json:"xudpProxyUDP443"`
		}
		if json.Unmarshal(old, &mux) != nil {
			return nil, errLegacyOutbound
		}
		delete(out, "mux")
		// Prefer a deliberate native configuration if both spellings exist.
		if mux.Enabled && settings["multiplex"] == nil {
			if protocol != "vless" && protocol != "vmess" {
				return nil, errLegacyMuxProtocol
			}
			if mux.Concurrency == 0 {
				mux.Concurrency = 8 // old Xray default
			}
			// A negative XUDP setting disables *all* UDP multiplex in old
			// Xray even when the TCP pool is on. The new API's zero UDP pool
			// instead reuses the TCP pool; do not silently change that policy.
			if (mux.Concurrency > 0 && mux.XudpConcurrency < 0) ||
				(mux.Concurrency < 0 && mux.XudpConcurrency <= 0 && (mux.UDP443 == "" || mux.UDP443 == "reject")) {
				return nil, errLegacyMuxUDP
			}
			var err error
			settings["multiplex"], err = json.Marshal(map[string]any{
				"maxInnerConns": max(mux.Concurrency, 0), "xudpMaxInnerConns": max(mux.XudpConcurrency, 0),
				"xudpProxyUDP443": mux.UDP443,
			})
			if err != nil {
				return nil, err
			}
		}
	}
	if len(settings) > 0 || out["settings"] != nil {
		var err error
		out["settings"], err = json.Marshal(settings)
		if err != nil {
			return nil, err
		}
	}
	return json.Marshal(out)
}

func mergeJSON(into, from jsonObject) bool {
	for key, val := range from {
		if previous, ok := into[key]; ok && !bytes.Equal(previous, val) {
			return false
		}
		into[key] = val
	}
	return true
}
