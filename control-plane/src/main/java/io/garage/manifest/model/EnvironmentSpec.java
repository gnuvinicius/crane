package io.garage.manifest.model;

import io.garage.catalog.entity.Project;
import io.garage.infra.entity.Environment;

import java.time.Instant;

public record EnvironmentSpec(
        String name,
        String project,
        String awsRegion,
        String awsAccountId
) implements Spec {

    public Environment toEntity(Project project) {
        Environment env = new Environment();
        env.name = this.name;
        env.project = project;
        env.awsRegion = this.awsRegion;
        env.awsAccountId = awsAccountId;
        env.createdAt = Instant.now();

        env.persistAndFlush();
        return env;
    }
}
