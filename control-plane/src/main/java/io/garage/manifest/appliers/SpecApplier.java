package io.garage.manifest.appliers;

import io.garage.manifest.model.Spec;

import java.util.List;

public interface SpecApplier<T extends Spec> {

    Class<T> specType();

    void apply(List<T> specs);

    default void applyRaw(List<Spec> specs) {
        if (specs == null || specs.isEmpty()) {
            return;
        }

        List<T> typedSpecs = specs.stream().map(specType()::cast).toList();
        apply(typedSpecs);
    }
}
