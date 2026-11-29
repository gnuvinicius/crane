package io.garage.manifest.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.garage.infra.entity.Environment;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.infra.entity.ResourceStatusEnum;
import io.garage.infra.entity.ResourceTypeEnum;
import io.garage.manifest.dispatcher.*;
import io.garage.manifest.model.ResourceSpec;
import io.garage.orchestration.entity.ProvisioningTask;
import io.garage.orchestration.entity.TaskActionEnum;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class InfrastructureResourceSpecApplier implements SpecApplier<ResourceSpec> {

    private static final Logger log = LoggerFactory.getLogger(InfrastructureResourceSpecApplier.class);

    @Inject
    ObjectMapper jsonMapper;

    @Override
    public Class<ResourceSpec> specType() {
        return ResourceSpec.class;
    }

    @Override
    public void apply(List<ResourceSpec> specs, ApplyContext context) {
        List<ProvisioningTask> tasks = reconcile(specs, context, jsonMapper);
    }

    private List<ProvisioningTask> reconcile(
            List<ResourceSpec> desiredResources,
            ApplyContext context,
            ObjectMapper jsonMapper
    ) {

        Map<String, List<ResourceSpec>> resourcesByEnv = desiredResources.stream()
                .collect(Collectors.groupingBy(
                        ResourceSpec::environment,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<ProvisioningTask> createdTasks = new ArrayList<>();

        for (var entry : resourcesByEnv.entrySet()) {
            List<ResourceSpec> envDesiredResources = entry.getValue();

            Environment environment = Environment.findByNameRequired(entry.getKey());
            List<ProvisioningTask> tasks = reconcileEnvironment(environment, envDesiredResources, context, jsonMapper);
            if (tasks != null) {
                createdTasks.addAll(tasks);
            }
        }

        return createdTasks;
    }

    private List<ProvisioningTask> reconcileEnvironment(
            Environment environment,
            List<ResourceSpec> envDesiredResources,
            ApplyContext context,
            ObjectMapper jsonMapper) {
        List<ProvisioningTask> tasks = new ArrayList<>();

        HashMap<String, InfrastructureResource> existingByName = InfrastructureResource
                .findAllByEnvironment(environment)
                .stream()
                .collect(Collectors.toMap(
                        r -> r.name,
                        Function.identity(),
                        (first, second) -> first,
                        HashMap::new
                ));

        boolean hasChanges = false;

        for (ResourceSpec desired : envDesiredResources) {
            InfrastructureResource existing = existingByName.remove(desired.name());

            if (existing == null) {
                InfrastructureResource created = desired.toEntity(environment, jsonMapper);
                var task = new ProvisioningTask(created, context.userEntity(), TaskActionEnum.CREATE);
                tasks.add(task);
                hasChanges = true;
            } else {
                // UPDATE:
                String newConfigJson = desired.serializeConfiguration(jsonMapper);
                if (hasResourceChanged(existing, desired.type(), newConfigJson, jsonMapper)) {
                    existing.type = desired.type();
                    existing.configurationJson = newConfigJson;
                    existing.status = ResourceStatusEnum.PENDING;
                    existing.persistAndFlush();
                    var task = new ProvisioningTask(existing, context.userEntity(), TaskActionEnum.UPDATE);
                    tasks.add(task);
                    hasChanges = true;
                }
            }

            for (InfrastructureResource orphan : existingByName.values()) {
                if (orphan.status != ResourceStatusEnum.DELETING) {
                    orphan.status = ResourceStatusEnum.DELETING;
                    orphan.persistAndFlush();
                    var task = new ProvisioningTask(orphan, context.userEntity(), TaskActionEnum.DESTROY);
                    tasks.add(task);
                    hasChanges = true;
                }
            }
        }

        if (!hasChanges) {
            return null;
        }

        return tasks;
    }

    private boolean hasResourceChanged(
            InfrastructureResource existing,
            ResourceTypeEnum newType,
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
