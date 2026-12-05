package cmd

import (
	"context"
	"fmt"
	"os"
	"text/tabwriter"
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

		resp, err := manifestClient.ApplyManifest(authCtx, &gen.ManifestRequest{
			YamlContent: yamlBytes,
		})
		if err != nil {
			return fmt.Errorf("erro ao aplicar manifesto: %w", client.FormatError(err))
		}

		w := tabwriter.NewWriter(cmd.OutOrStdout(), 0, 0, 3, ' ', 0)

		if len(resp.GetResources()) > 0 {
			_, err := fmt.Fprintln(w, "RECURSOS:")
			if err != nil {
				return err
			}
			_, err = fmt.Fprintln(w, "KIND\tNAME\tENVIRONMENT\tACTION\tSTATUS")
			if err != nil {
				return err
			}
			for _, r := range resp.GetResources() {
				env := r.GetEnvironment()
				if env == "" {
					env = ""
				}
				_, err := fmt.Fprintf(w, "%s\t%s\t%s\t%s\t%s\n",
					r.GetKind(),
					r.GetName(),
					env,
					r.GetAction().String(),
					r.GetStatus())
				if err != nil {
					return err
				}
			}
		}

		if len(resp.GetTasks()) > 0 {
			if len(resp.GetResources()) > 0 {
				_, err := fmt.Fprintln(w)
				if err != nil {
					return err
				}
			}
			_, err := fmt.Fprintln(w, "TASKS DE PROVISIONAMENTO:")
			if err != nil {
				return err
			}
			_, err = fmt.Fprintln(w, "TASK ID\tRESOURCE\tENVIRONMENT\tACTION")
			if err != nil {
				return err
			}
			for _, t := range resp.GetTasks() {
				env := t.GetEnvironment()
				if env == "" {
					env = "-"
				}
				_, err := fmt.Fprintf(w, "%d\t%s\t%s\t%s\n",
					t.GetTaskId(),
					t.GetResourceName(),
					env,
					t.GetAction(),
				)
				if err != nil {
					return err
				}
			}
		}

		if len(resp.GetResources()) == 0 && len(resp.GetTasks()) == 0 {
			_, err := fmt.Fprintln(w, "Nenhuma alteração aplicada.")
			if err != nil {
				return err
			}
		}

		return w.Flush()
	},
}
