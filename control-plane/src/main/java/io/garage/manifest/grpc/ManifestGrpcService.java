package io.garage.manifest.grpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.garage.common.GrpcMessage;
import io.garage.common.Validators;
import io.garage.exceptions.DomainException;
import io.garage.manifest.dispatcher.ManifestKindEnum;
import io.garage.manifest.model.Manifest;
import io.garage.manifest.dispatcher.SpecDispatcher;
import io.garage.manifest.model.Spec;
import io.grpc.stub.StreamObserver;
import io.quarkus.grpc.GrpcService;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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

    @Override
    public void applyManifest(ManifestRequest request, StreamObserver<ApplyManifestResponse> response) {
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

                            specByKind.values().forEach(specDispatcher::dispatch);

                            return ApplyManifestResponse.newBuilder().setTaskId("").build();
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
