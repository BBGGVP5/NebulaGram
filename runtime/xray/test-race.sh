#!/usr/bin/env bash
set -euo pipefail
# Optional GO_BOOTSTRAP_DIR is for a verified test toolchain, not a dependency upgrade.
if ! command -v go >/dev/null; then
  root=${GO_BOOTSTRAP_DIR:-/tmp/nebulalink-go}
  mkdir -p "$root"
  curl --connect-timeout 30 --max-time 300 -fsSL https://go.dev/dl/go1.27.5.linux-amd64.tar.gz -o "$root/go.tar.gz"
  echo "174b28eaedab04ef98bf14ee72d24122d14f66fcde618c76028b61d9f88fff91  $root/go.tar.gz" | sha256sum -c -
  tar -xzf "$root/go.tar.gz" -C "$root"
  export PATH="$root/go/bin:$PATH"
fi
cd "$(dirname "$0")/../.."
go version
go test -race -count=1 ./core/... ./runtime/xray/... ./bind/... -timeout 120s
