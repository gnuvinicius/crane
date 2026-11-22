package cmd

import (
	"context"
	"fmt"
	"os"
	"strings"
	"time"

	"github.com/gnuvinicius/forge/cli/gen"
	"github.com/gnuvinicius/forge/cli/internal/client"
	"github.com/gnuvinicius/forge/cli/internal/config"
	"github.com/spf13/cobra"
	"golang.org/x/term"
)

var serverAddr string

var rootCmd = &cobra.Command{
	Use:   "forge",
	Short: "CLI oficial do forge IDP",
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

var loginCmd = &cobra.Command{
	Use:   "login",
	Short: "Autentica no control plane e salva o token JWT",
	RunE: func(cmd *cobra.Command, args []string) error {
		username, _ := cmd.Flags().GetString("username")
		password, _ := cmd.Flags().GetString("password")

		if password == "" {
			var err error
			password, err = promptPassword()
			if err != nil {
				return fmt.Errorf("erro ao ler senha: %w", err)
			}
		}

		if password == "" {
			return fmt.Errorf("a senha não pode ser vazia")
		}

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

var applyCmd = &cobra.Command{
	Use:   "apply -f manifest.yml",
	Short: "Aplica um manifesto YAML no control plane",
	RunE: func(cmd *cobra.Command, args []string) error {
		filePath, _ := cmd.Flags().GetString("file")

		token, err := config.LoadToken()
		if err != nil {
			return fmt.Errorf("token não encontrado, execute 'garage login' primeiro: %w", err)
		}

		yamlBytes, err := os.ReadFile(filePath)
		if err != nil {
			return fmt.Errorf("erro ao ler arquivo %s: %w", filePath, err)
		}

		conn, err := client.NewConnection(serverAddr)
		if err != nil {
			return err
		}

		ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		defer cancel()

		authCtx := client.WithAuth(ctx, token)

		manifestClient := gen.NewManifestServiceClient(conn)

		_, err = manifestClient.ApplyManifest(authCtx, &gen.ManifestRequest{
			YamlContent: yamlBytes,
		})
		if err != nil {
			return fmt.Errorf("erro ao aplicar manifesto: %w", err)
		}

		fmt.Println("manifesto aplicado com sucesso.")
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
	//_ = loginCmd.MarkFlagRequired("password")

	applyCmd.Flags().StringP("file", "f", "", "Caminho para o arquivo manifest.yml")
	_ = applyCmd.MarkFlagRequired("file")

	rootCmd.AddCommand(loginCmd, applyCmd)
}
