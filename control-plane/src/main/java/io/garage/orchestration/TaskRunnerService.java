package io.garage.orchestration;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.garage.enums.ResourceStatusEnum;
import io.garage.enums.ResourceType;
import io.garage.infra.entity.Environment;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.orchestration.entity.ProvisioningTask;
import io.garage.orchestration.entity.TaskAction;
import io.garage.orchestration.entity.TaskStatus;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.util.ClassPathUtils;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

@ApplicationScoped
public class TaskRunnerService {

    private static final Logger log = LoggerFactory.getLogger(TaskRunnerService.class);
    public static final String TFVARS_JSON = "terraform.tfvars.json";

    @ConfigProperty(name = "idp.terraform.modules-dir")
    Optional<String> externalModulesDir;

    @Inject
    ObjectMapper mapper;

    public void executeTasks(List<Long> taskIds) {
        for (Long taskId : taskIds) {
            runSingleTask(taskId);
        }
    }

    private void runSingleTask(Long taskId) {
        Path workspace = null;
        StringBuilder applyLog = new StringBuilder();
        TaskExecutionData data = getTaskExecutionData(taskId);

        if (data == null) return;

        AwsCredentials creds = new AwsCredentials(data.environment);

        try {
            workspace = Files.createTempDirectory("idp-tf-task-" + data.taskId + "-");
            prepareModuleWorkspace(data.moduleType.toString().toLowerCase(), workspace);

            Path tfVarsFile = workspace.resolve(TFVARS_JSON);
            mapper.writeValue(tfVarsFile.toFile(), data.variables);

            String stateKey = data.environment + "/" + data.resourceName + "/terraform.tfstate";
            runCommand(workspace, applyLog, creds,
                    "terraform", "init",
                    "-input=false",
                    "-no-color",
                    "-backend-config=key=" + stateKey
            );

            if (data.action() == TaskAction.DESTROY) {
                runCommand(workspace, applyLog, creds,
                        "terraform", "destroy",
                        "-auto-approve",
                        "-input=false",
                        "-no-color"
                );
            } else {
                runCommand(workspace, applyLog, creds,
                        "terraform", "apply",
                        "-auto-approve",
                        "-input=false",
                        "-no-color"
                );
            }

            String outputsJson = "{}";
            if (data.action() != TaskAction.DESTROY) {
                StringBuilder outputBuffer = new StringBuilder();
                runCommand(workspace, outputBuffer, creds, "terraform", "output", "-json");
                outputsJson = outputBuffer.toString();
            }

            finalizeTask(data.taskId(), data.resourceId(), true, applyLog.toString(), outputsJson, data.action());
        } catch (Exception ex) {
            log.error("Falha ao executar Terraform para task {}", data.taskId(), ex);
            applyLog.append("\n[IDP ERROR] ").append(ex.getMessage());
            finalizeTask(data.taskId(), data.resourceId(), false, applyLog.toString(), null, data.action());
        } finally {
            if (workspace != null) {
                deleteDirectoryQuietly(workspace);
            }
        }
    }

    private static @Nullable TaskExecutionData getTaskExecutionData(Long taskId) {
        return QuarkusTransaction.requiringNew().call(() -> {
            ProvisioningTask task = ProvisioningTask.findById(taskId);
            if (task == null || task.status != TaskStatus.QUEUED) {
                return null;
            }
            task.status = TaskStatus.RUNNING;
            return new TaskExecutionData(
                    task.id,
                    task.resource.id,
                    task.resource.type, // ex: "postgres-db"
                    task.resource.environment.name,
                    task.resource.environment,
                    task.resource.name,
                    task.action,
                    task.resource.configurationJson
            );
        });
    }

    private void runCommand(Path workspace,
                            StringBuilder applyLog,
                            AwsCredentials creds,
                            String... command)
            throws IOException, InterruptedException {

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.directory(workspace.toFile());
        pb.redirectErrorStream(true);

        Map<String, String> env = pb.environment();
        env.put("TF_IN_AUTOMATION", "true");

        if (creds != null) {
            env.put("AWS_ACCESS_KEY_ID", creds.accessKeyId());
            env.put("AWS_SECRET_ACCESS_KEY", creds.secretAccessKey());
            env.put("AWS_REGION", creds.region());
        }

        Process process = pb.start();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                applyLog.append(line).append("\n");
            }
        }

        boolean finished = process.waitFor(15, TimeUnit.MINUTES);
        if (!finished) {
            process.destroyForcibly();
            throw new RuntimeException("Timeout execido ao executor" + String.join(" ", command));
        }

        if (process.exitValue() != 0) {
            throw new RuntimeException("Comando falou com exit code " + process.exitValue());
        }
    }

    private void prepareModuleWorkspace(String moduleType, Path workspace) throws IOException {
        // 1. Se o usuário montou um diretório externo (ex: volume Docker), usa ele
        if (externalModulesDir.isPresent() && !externalModulesDir.get().isBlank()) {
            Path externalModule = Path.of(externalModulesDir.get(), moduleType);
            if (!Files.isDirectory(externalModule)) {
                throw new IllegalArgumentException("Módulo não encontrado no diretório externo: " + externalModule);
            }
            copyDirectory(externalModule, workspace);
            return;
        }

        // 2. Fallback: extrai o módulo embutido no JAR / classpath
        String resourcePath = "/terraform-modules/" + moduleType;
        ClassPathUtils.consumeAsPaths(resourcePath, modulePath -> {
            try {
                copyDirectory(modulePath, workspace);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    private void finalizeTask(Long taskId, Long resourceId, boolean success,
                              String applyLog, String outputsJson, TaskAction action) {
        QuarkusTransaction.requiringNew().run(() -> {
            ProvisioningTask task = ProvisioningTask.findById(taskId);
            InfrastructureResource resource = InfrastructureResource.findById(resourceId);

            if (task != null) {
                task.status = success ? TaskStatus.SUCCESS : TaskStatus.FAILED;
                task.executionLogs = applyLog;
            }

            if (resource != null) {
                if (!success) {
                    resource.status = ResourceStatusEnum.FAILED;
                } else if (action == TaskAction.DESTROY) {
                    resource.status = ResourceStatusEnum.DESTROYED;
                } else {
                    resource.status = ResourceStatusEnum.READY;
                    resource.outputsJson = outputsJson;
                }
            }
        });
    }

    private void deleteDirectoryQuietly(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder())
                    .map(Path::toFile)
                    .forEach(java.io.File::delete);
        } catch (IOException ex) {
            log.warn("Não foi possível remover workspace temporário: {}", dir, ex);
        }
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        try (Stream<Path> stream = Files.walk(source)) {
            for (Path src : stream.toList()) {
                Path dest = target.resolve(source.relativize(src));
                if (Files.isDirectory(src)) {
                    Files.createDirectories(dest);
                } else {
                    Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private record TaskExecutionData(
            Long taskId,
            Long resourceId,
            ResourceType moduleType,
            String environmentName,
            Environment environment,
            String resourceName,
            TaskAction action,
            String variables
    ) {
    }
}
