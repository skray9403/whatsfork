#!/usr/bin/env bash
set -euo pipefail

mkdir -p ../app/libs
go get go.mau.fi/whatsmeow@latest github.com/mattn/go-sqlite3@latest google.golang.org/protobuf@latest
go get -tool golang.org/x/mobile/cmd/gobind
go mod tidy
gomobile bind -v -target=android -androidapi 29 -javapkg=com.whatsfork -o ../app/libs/whatsmeow-bridge.aar .
echo "Built ../app/libs/whatsmeow-bridge.aar"
