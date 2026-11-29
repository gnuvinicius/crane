package cmd

import (
	"context"
	"fmt"
	"os"
	"time"

	"github.com/gnuvinicius/crane/cli/gen"
	"github.com/gnuvinicius/crane/cli/internal/client"
	"github.com/gnuvinicius/crane/cli/internal/config"
	"github.com/spf13/cobra"
)

var ApplyCmd = &cobra.Command{
	Use:          "apply -f manifest.yml",
	Short:        "Aplica um manifesto YAML no control plane",
	SilenceUsage: true,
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
		defer func() {
			_ = conn.Close()
		}()

		ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
		defer cancel()

		authCtx := client.WithAuth(ctx, token)

		manifestClient := gen.NewManifestServiceClient(conn)

		_, err = manifestClient.ApplyManifest(authCtx, &gen.ManifestRequest{
			YamlContent: yamlBytes,
		})
		if err != nil {
			return fmt.Errorf("erro ao aplicar manifesto: %w", client.FormatError(err))
		}

		fmt.Println("manifesto aplicado com sucesso.")
		return nil
	},
}
