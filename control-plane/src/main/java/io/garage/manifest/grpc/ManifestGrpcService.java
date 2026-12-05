package io.garage.manifest.grpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.garage.auth.User;
import io.garage.auth.UserRoleEnum;
import io.garage.common.GrpcMessage;
import io.garage.common.Validators;
import io.garage.exceptions.DomainException;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ManifestKindEnum;
import io.garage.manifest.model.Manifest;
import io.garage.manifest.dispatcher.SpecDispatcher;
import io.garage.manifest.model.Spec;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import io.quarkus.grpc.GrpcService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@GrpcService
public class ManifestGrpcService extends ManifestServiceGrpc.ManifestServiceImplBase {

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

    private static final Logger log = LoggerFactory.getLogger(ManifestGrpcService.class);

    @Inject
    SpecDispatcher specDispatcher;

    @Inject
    JsonWebToken jwt;

    @Override
    public void applyManifest(ManifestRequest request, StreamObserver<ApplyResponse> response) {
        Uni.createFrom().item(() ->
                        QuarkusTransaction.requiringNew().call(() -> {
                            Validators.validateYamlContent(request.getYamlContent());

                            Manifest manifest = yamlMapper.readValue(
                                    request.getYamlContent().toByteArray(),
                                    Manifest.class);

                            Map<ManifestKindEnum, List<Spec>> specByKind = manifest.metadata.stream()
                                    .collect(Collectors.groupingBy(
                                            metadata -> metadata.kind,
                                            LinkedHashMap::new,
                                            Collectors.mapping(metadata ->
                                                    metadata.spec, Collectors.toList())
                                    ));

                            ApplyContext context = buildContext();

                            specByKind.values().forEach(spec -> specDispatcher.dispatch(spec, context));

                            List<ProvisioningTaskSummary> allTasks = context.generatedTasks().stream()
                                    .map(task -> ProvisioningTaskSummary.newBuilder()
                                            .setTaskId(task.id)
                                            .setResourceName(task.resource.name)
                                            .setEnvironment(task.resource.environment.name)
                                            .setAction(task.action.name())
                                            .build())
                                    .collect(Collectors.toList());

                            return ApplyResponse.newBuilder()
                                    .addAllResources(context.appliedResources())
                                    .addAllTasks(allTasks)
                                    .build();
                        })
                ).runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
                .onFailure(DomainException.class).invoke(e ->
                        log.error("error to apply manfest: {}", e.getMessage()))
                .onFailure(e -> !(e instanceof DomainException)).invoke(e ->
                        log.error("Unexpected error to apply manifest: {}", e.getMessage(), e))
                .subscribe().with(resp -> {
                            response.onNext(resp);
                            response.onCompleted();
                        }, error -> response.onError(GrpcMessage.toGrpcError(error))
                );
    }

    private ApplyContext buildContext() {
        if (jwt == null || jwt.getSubject() == null) {
            throw Status.UNAUTHENTICATED
                    .withDescription("Invalid JWT token")
                    .asRuntimeException();
        }

        Long userId = Long.valueOf(jwt.getSubject());
        User entity = User.findById(userId);
        if (entity == null) {
            throw Status.UNAUTHENTICATED.asRuntimeException();
        }

        UserRoleEnum role = jwt.getGroups().contains("ADMIN")
                ? UserRoleEnum.ADMIN
                : UserRoleEnum.DEVELOPER;

        return new ApplyContext(
                entity.id,
                entity.username,
                entity.email,
                role, entity,
                new ArrayList<>(),
                new ArrayList<>()
        );
    }
}
