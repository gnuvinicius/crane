package client

import (
	"fmt"

	"google.golang.org/grpc/codes"
	"google.golang.org/grpc/status"
)

func FormatError(err error) error {
	st, ok := status.FromError(err)
	if !ok {
		return err
	}

	switch st.Code() {
	case codes.Unavailable:
		return fmt.Errorf("não foi possível conectar ao control plane (verifique se o servidor está ativo)")
	case codes.Unauthenticated:
		return fmt.Errorf("sessão inválida ou expirada — execute 'crane login' novamente")
	case codes.PermissionDenied:
		return fmt.Errorf("acesso negado: %s", st.Message())
	default:
		return fmt.Errorf("%s", st.Message())

	}
}
