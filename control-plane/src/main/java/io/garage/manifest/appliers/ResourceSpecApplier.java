package io.garage.manifest.appliers;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.garage.auth.ApplyContext;
import io.garage.auth.JwtServerInterceptor;
import io.garage.auth.User;
import io.garage.infra.entity.Environment;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.enums.ResourceStatusEnum;
import io.garage.enums.ResourceType;
import io.garage.manifest.grpc.ApplyAction;
import io.garage.manifest.model.ResourceSpec;
import io.garage.orchestration.entity.ProvisioningTask;
import io.garage.orchestration.entity.TaskAction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class ResourceSpecApplier implements SpecApplier<ResourceSpec> {

    private static final Logger log = LoggerFactory.getLogger(ResourceSpecApplier.class);

    @Inject
    ObjectMapper jsonMapper;

    @Override
    public Class<ResourceSpec> specType() {
        return ResourceSpec.class;
    }

    @Override
    public void apply(List<ResourceSpec> specs) {
        Map<String, List<ResourceSpec>> resourcesSpecsByEnv = specs.stream()
                .collect(Collectors.groupingBy(
                        ResourceSpec::environment,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        for (var entry : resourcesSpecsByEnv.entrySet()) {
            List<ResourceSpec> envDesiredResources = entry.getValue();

            Environment environment = Environment.findByNameRequired(entry.getKey());
            reconcile(environment, envDesiredResources, jsonMapper);
        }
    }

    private void reconcile(
            Environment environment,
            List<ResourceSpec> envDesiredResources,
            ObjectMapper jsonMapper) {

        HashMap<String, InfrastructureResource> resourcesByEnv = resolveResourceByEnv(environment);
        ApplyContext ctx = JwtServerInterceptor.APPLY_CONTEXT_KEY.get();
        User user = User.findByRequired(ctx.userId());

        for (ResourceSpec desired : envDesiredResources) {
            InfrastructureResource existing = resourcesByEnv.remove(desired.name());

            if (existing == null) {
                // CREATE:
                InfrastructureResource created = desired.toEntity(environment, jsonMapper);
                var task = new ProvisioningTask(created, user, TaskAction.CREATE);
                ctx.apply(created, ApplyAction.CREATED, task);
            } else {
                // UPDATE:
                String newConfigJson = desired.serializeConfiguration(jsonMapper);
                if (hasResourceChanged(existing, desired.type(), newConfigJson, jsonMapper)) {
                    existing.type = desired.type();
                    existing.configurationJson = newConfigJson;
                    existing.status = ResourceStatusEnum.PENDING;
                    existing.persistAndFlush();
                    var task = new ProvisioningTask(existing, user, TaskAction.UPDATE);
                    ctx.apply(existing, ApplyAction.UPDATED, task);
                }
            }
        }

        // DESTROY:
        for (InfrastructureResource orphan : resourcesByEnv.values()) {
            if (orphan.status != ResourceStatusEnum.DELETING) {
                orphan.status = ResourceStatusEnum.DELETING;
                orphan.persistAndFlush();
                var task = new ProvisioningTask(orphan, user, TaskAction.DESTROY);
                ctx.apply(orphan, ApplyAction.DELETING, task);
            }
        }
    }

    private static @NonNull HashMap<String, InfrastructureResource> resolveResourceByEnv(Environment environment) {
        return InfrastructureResource.findAllByEnvironment(environment)
                .stream()
                .collect(Collectors.toMap(
                        r -> r.name,
                        Function.identity(),
                        (first, second) -> first, // função de resolução de conflito (merge function)
                        HashMap::new
                ));
    }

    private boolean hasResourceChanged(
            InfrastructureResource existing,
            ResourceType newType,
            String newConfigJson,
            ObjectMapper jsonMapper
    ) {
        if (existing.type != newType) {
            return true;
        }

        try {
            String currentJson = existing.configurationJson != null ? existing.configurationJson : "{}";
            JsonNode currentTree = jsonMapper.readTree(currentJson);
            JsonNode newTree = jsonMapper.readTree(newConfigJson);
            return !currentTree.equals(newTree);
        } catch (JsonProcessingException e) {
            return Objects.equals(existing.configurationJson, newConfigJson);
        }
    }
}
