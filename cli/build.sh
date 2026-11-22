# Linux (amd64) - binário estático e reduzido (-ldflags="-s -w" remove símbolos de debug)
CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -ldflags="-s -w" -o dist/forge-linux-amd64 .

# macOS Apple Silicon (M1/M2/M3)
CGO_ENABLED=0 GOOS=darwin GOARCH=arm64 go build -ldflags="-s -w" -o dist/forge-darwin-arm64 .

# Windows
CGO_ENABLED=0 GOOS=windows GOARCH=amd64 go build -ldflags="-s -w" -o dist/forge-windows-amd64.exe .