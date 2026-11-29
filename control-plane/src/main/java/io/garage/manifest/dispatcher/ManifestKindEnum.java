package io.garage.manifest.dispatcher;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

public enum ManifestKindEnum {
    TEMPLATE,
    PROJECT,
    ENVIRONMENT,
    RESOURCE;

    @JsonCreator
    public static ManifestKindEnum fromValue(String value) {
        return ManifestKindEnum.valueOf(value.trim().toUpperCase(Locale.ROOT));
    }

    @JsonValue
    public String toValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
