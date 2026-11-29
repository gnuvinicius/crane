package cmd

import (
	"context"
	"fmt"
	"os"
	"strings"
	"time"

	"github.com/gnuvinicius/crane/cli/gen"
	"github.com/gnuvinicius/crane/cli/internal/client"
	"github.com/gnuvinicius/crane/cli/internal/config"
	"github.com/spf13/cobra"
	"golang.org/x/term"
)

var LoginCmd = &cobra.Command{
	Use:          "login",
	Short:        "Autentica no control plane e salva o token JWT",
	SilenceUsage: true,
	RunE: func(cmd *cobra.Command, args []string) error {
		username, _ := cmd.Flags().GetString("username")
		password, _ := cmd.Flags().GetString("password")

		password, err := validatePassword(password)
		if err != nil {
			return err
		}

		conn, err := client.NewConnection(serverAddr)
		if err != nil {
			return err
		}
		defer func() {
			_ = conn.Close()
		}()

		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()

		authClient := gen.NewAuthServiceClient(conn)
		resp, err := authClient.Login(ctx, &gen.LoginRequest{
			Username: username,
			Password: password,
		})
		if err != nil {
			return fmt.Errorf("falha no login %w", err)
		}

		if err := config.SaveToken(resp.GetToken()); err != nil {
			return fmt.Errorf("erro ao salvar token %w", err)
		}

		fmt.Println("Login realizado com sucesso.")
		return nil
	},
}

var CreateUserCmd = &cobra.Command{
	Use:          "create-user",
	Short:        "Cria novo usuario no control-plane",
	SilenceUsage: true,
	RunE: func(cmd *cobra.Command, args []string) error {
		username, _ := cmd.Flags().GetString("username")
		password, _ := cmd.Flags().GetString("password")
		email, _ := cmd.Flags().GetString("email")

		password, err := validatePassword(password)
		if err != nil {
			return err
		}

		conn, err := client.NewConnection(serverAddr)
		if err != nil {
			return err
		}
		defer func() {
			_ = conn.Close()
		}()

		ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()

		authClient := gen.NewAuthServiceClient(conn)
		resp, err := authClient.CreateUser(ctx, &gen.CreateUserRequest{
			Username: username,
			Password: password,
			Email:    email,
			Role:     "DEVELOPER",
		})

		fmt.Printf("%s", resp)
		fmt.Println("Usuario criado com sucesso.")
		return nil
	},
}

func promptPassword() (string, error) {
	fmt.Print("Senha: ")
	bytePassword, err := term.ReadPassword(int(os.Stdin.Fd()))
	fmt.Println()
	if err != nil {
		return "", err
	}
	return strings.TrimSpace(string(bytePassword)), nil
}

func validatePassword(password string) (string, error) {
	if password == "" {
		var err error
		password, err = promptPassword()
		if err != nil {
			return "", fmt.Errorf("erro ao ler senha: %w", err)
		}
	}

	if password == "" {
		return "", fmt.Errorf("a senha não pode ser vazia")
	}

	return password, nil
}
