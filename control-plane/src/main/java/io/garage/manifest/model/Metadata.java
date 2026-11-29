package io.garage.manifest.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.garage.manifest.dispatcher.ManifestKindEnum;

public class Metadata<T extends Spec> {

    public ManifestKindEnum kind;
    public T spec;

    public Metadata(ManifestKindEnum kind, T specNode) {
        this.kind = kind;
        this.spec = specNode;
    }

    @JsonCreator
    public static Metadata<Spec> fromYaml(
            @JsonProperty("kind") ManifestKindEnum kind,
            @JsonProperty("spec") JsonNode specNode) {
        return new Metadata<>(kind, Spec.parse(kind, specNode));
    }

    public ManifestKindEnum getKind() { return kind; }
    public void setKind(ManifestKindEnum kind) { this.kind = kind; }

    public T getSpec() { return this.spec; }
    public void setSpec(T spec) { this.spec = spec; }
}
