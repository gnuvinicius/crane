package io.garage.auth;

import io.garage.enums.UserRoleEnum;
import io.garage.enums.ManifestKindEnum;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.manifest.grpc.AppliedResource;
import io.garage.manifest.grpc.ApplyAction;
import io.garage.orchestration.entity.ProvisioningTask;

import java.util.List;

public record ApplyContext(
        Long userId,
        String username,
        UserRoleEnum role,
        List<AppliedResource> appliedResources,
        List<ProvisioningTask> generatedTasks
) {
    public boolean isAdmin() {
        return role == UserRoleEnum.ADMIN;
    }

    public void apply(InfrastructureResource resource, ApplyAction action, ProvisioningTask task) {

        this.generatedTasks.add(task);

        this.appliedResources.add(AppliedResource.newBuilder()
                .setKind(ManifestKindEnum.RESOURCE.name())
                .setName(resource.name)
                .setEnvironment(resource.environment.name)
                .setAction(action)
                .setStatus(resource.status.name())
                .build());
    }
}
