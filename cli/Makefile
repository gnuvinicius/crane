PROTO_DIR := ../proto
GEN_DIR := gen
PROTO_FILES := $(wildcard $(PROTO_DIR)/*.proto)
BINARY_NAME := crane
GOPATH := $(shell go env GOPATH)

export PATH := $(PATH):$(GOPATH)/bin

.PHONY: proto build install clean tools

proto-go:
	rm -rf $(GEN_DIR)
	mkdir -p $(GEN_DIR)
	protoc \
		--proto_path=$(PROTO_DIR) \
		--go_out=$(GEN_DIR) --go_opt=paths=source_relative \
		--go-grpc_out=$(GEN_DIR) --go-grpc_opt=paths=source_relative \
		../proto/auth.proto ../proto/catalog.proto ../proto/manifest.proto

build:
	CGO_ENABLED=0 go build -ldflags="-s -w" -o dist/$(BINARY_NAME) .

install:
	mkdir -p $(GOPATH)/bin
	CGO_ENABLED=0 go build -ldflags="-s -w" -o $(GOPATH)/bin/$(BINARY_NAME) .

clean:
	rm -rf $(GEN_DIR) dist/

tools:
	go install google.golang.org/protobuf/cmd/protoc-gen-go@latest
	go install google.golang.org/grpc/protoc-gen-go-grpc@latest