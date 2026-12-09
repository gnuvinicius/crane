package io.garage.manifest.grpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.garage.auth.ApplyContext;
import io.garage.auth.JwtServerInterceptor;
import io.garage.common.GrpcMessage;
import io.garage.common.Validators;
import io.garage.enums.ManifestKindEnum;
import io.garage.exceptions.DomainException;
import io.garage.manifest.dispatcher.SpecDispatcher;
import io.garage.manifest.model.Manifest;
import io.garage.manifest.model.Spec;
import io.garage.orchestration.TaskPersistedEvent;
import io.grpc.stub.StreamObserver;
import io.quarkus.grpc.GrpcService;
import io.quarkus.grpc.RegisterInterceptor;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@GrpcService
@RegisterInterceptor(JwtServerInterceptor.class)
public class ManifestGrpcService extends ManifestServiceGrpc.ManifestServiceImplBase {

    private final ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());

    private static final Logger log = LoggerFactory.getLogger(ManifestGrpcService.class);

    @Inject
    SpecDispatcher specDispatcher;

    @Inject
    Event<TaskPersistedEvent> tasksEvent;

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

                            specByKind.values().forEach(spec -> specDispatcher.dispatch(spec));

                            ApplyContext ctx = JwtServerInterceptor.APPLY_CONTEXT_KEY.get();

                            List<ProvisioningTaskSummary> allTasks = ctx.generatedTasks().stream()
                                    .map(task -> ProvisioningTaskSummary.newBuilder()
                                            .setTaskId(task.id)
                                            .setResourceName(task.resource.name)
                                            .setEnvironment(task.resource.environment.name)
                                            .setAction(task.action.name())
                                            .build())
                                    .collect(Collectors.toList());

                            tasksEvent.fire(new TaskPersistedEvent(
                                    ctx.generatedTasks()
                                            .stream()
                                            .map(t -> t.id)
                                            .toList())
                            );

                            return ApplyResponse.newBuilder()
                                    .addAllResources(ctx.appliedResources())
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
}
