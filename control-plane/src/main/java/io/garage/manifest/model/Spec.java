package io.garage.manifest.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.garage.manifest.dispatcher.ManifestKindEnum;
import io.grpc.Status;

public interface Spec {

    ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    default void validateRules() {}

    static Spec parse(ManifestKindEnum type, JsonNode spec) {
        if (type == null) {
            throw Status.INVALID_ARGUMENT
                    .withDescription("Missing required field 'type' in metadata entry")
                    .asRuntimeException();
        }

        if (spec == null || spec.isNull()) {
            throw Status.INVALID_ARGUMENT
                    .withDescription("Missing required field 'spec' in metadata entry")
                    .asRuntimeException();
        }

        Class<? extends Spec> targetClass = resolveTargetClass(type);

        try {
            Spec parsed = YAML_MAPPER.treeToValue(spec, targetClass);
            parsed.validateRules();
            return parsed;
        } catch (JsonProcessingException e) {
            throw Status.INVALID_ARGUMENT
                    .withDescription("Error in YAML syntax: " + e.getMessage())
                    .asRuntimeException();
        }
    }

    private static Class<? extends Spec> resolveTargetClass(ManifestKindEnum kind) {
        return switch (kind) {
            case ManifestKindEnum.PROJECT -> ProjectSpec.class;
            case ManifestKindEnum.TEMPLATE -> TemplateSpec.class;
            case ManifestKindEnum.ENVIRONMENT -> EnvironmentSpec.class;
            case ManifestKindEnum.RESOURCE -> ResourceSpec.class;
            default -> throw Status.INVALID_ARGUMENT
                    .withDescription("Unknow metadata kind: " + kind)
                    .asRuntimeException();
        };
    }
}
