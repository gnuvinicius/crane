package io.garage.manifest.service;

import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.EnvironmentSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class EnvironmentSpecApplier implements SpecApplier<EnvironmentSpec> {

    private static final Logger log = LoggerFactory.getLogger(EnvironmentSpecApplier.class);

    @Override
    public Class<EnvironmentSpec> specType() {
        return EnvironmentSpec.class;
    }

    @Override
    public ApplyResult apply(EnvironmentSpec spec, ApplyContext context) {
        return null;
    }
}
