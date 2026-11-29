package cmd

import (
	"os"

	"github.com/spf13/cobra"
)

var serverAddr string

var rootCmd = &cobra.Command{
	Use:   "crane",
	Short: "CLI oficial do forge IDP",
}

func Execute() {
	if err := rootCmd.Execute(); err != nil {
		os.Exit(1)
	}
}

func init() {
	rootCmd.PersistentFlags().StringVar(&serverAddr, "server", "localhost:8080", "Endereço gRPC do control plane")

	LoginCmd.Flags().StringP("username", "u", "", "Usuário")
	LoginCmd.Flags().StringP("password", "p", "", "Senha")
	_ = LoginCmd.MarkFlagRequired("username")

	CreateUserCmd.Flags().StringP("username", "u", "", "Usuário")
	CreateUserCmd.Flags().StringP("password", "p", "", "Senha")
	CreateUserCmd.Flags().StringP("email", "e", "", "E-mail")
	_ = CreateUserCmd.MarkFlagRequired("username")
	_ = CreateUserCmd.MarkFlagRequired("email")

	ApplyCmd.Flags().StringP("file", "f", "", "Caminho para o arquivo manifest.yml")
	_ = ApplyCmd.MarkFlagRequired("file")

	rootCmd.AddCommand(LoginCmd, ApplyCmd, CreateUserCmd)
}
