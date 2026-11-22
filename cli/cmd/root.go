package cmd

import (
	"context"
	"fmt"
	"os"
	"time"

	"github.com/gnuvinicius/forge/cli/gen"
	"github.com/gnuvinicius/forge/cli/internal/client"
	"github.com/gnuvinicius/forge/cli/internal/config"
	"github.com/spf13/cobra"
)

var serverAddr string

var rootCmd = &cobra.Command{
	Use:   "forge",
	Short: "CLI oficial do forge IDP",
}

var loginCmd = &cobra.Command{
	Use:   "login",
	Short: "Autentica no control plane e salva o token JWT",
	RunE: func(cmd *cobra.Command, args []string) error {
		username, _ := cmd.Flags().GetString("username")
		password, _ := cmd.Flags().GetString("password")

		conn, err := client.NewConnection(serverAddr)
		if err != nil {
			return err
		}
		defer conn.Close()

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

func Execute() {
	if err := rootCmd.Execute(); err != nil {
		os.Exit(1)
	}
}

func init() {
	rootCmd.PersistentFlags().StringVar(&serverAddr, "server", "localhost:8080", "Endereço gRPC do control plane")

	loginCmd.Flags().StringP("username", "u", "", "Usuário")
	loginCmd.Flags().StringP("password", "p", "", "Senha")
	_ = loginCmd.MarkFlagRequired("username")
	_ = loginCmd.MarkFlagRequired("password")

	rootCmd.AddCommand(loginCmd)
}
