package io.garage.manifest.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.garage.infra.entity.Environment;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.infra.entity.ResourceStatusEnum;
import io.garage.infra.entity.ResourceTypeEnum;

import java.util.Map;

public record InfrastructureResourceSpec(
        String environment,
        String name, // ex: "payment-db", "assets-bucket"
        String type, // Tipo do recurso cloud gerenciado (ex.: RDS, S3, ECS, EC2).
        Map<String, Object> configuration
) implements Spec {

    public InfrastructureResource toEntity(Environment environment, ObjectMapper jsonMapper) {
        var resource = new InfrastructureResource();
        resource.name = this.name;
        resource.environment = environment;
        resource.type = ResourceTypeEnum.valueOf(this.type);
        resource.status = ResourceStatusEnum.PENDING;
        resource.configurationJson = serializeConfiguration(jsonMapper);
        resource.persistAndFlush();
        return resource;
    }

    private String serializeConfiguration(ObjectMapper jsonMapper) {
        try {
            Map<String, Object> safeConfig = (this.configuration != null) ? this.configuration : Map.of();
            return jsonMapper.writeValueAsString(safeConfig);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Falha ao serializar 'configuration' para JSON", e);
        }
    }
}
