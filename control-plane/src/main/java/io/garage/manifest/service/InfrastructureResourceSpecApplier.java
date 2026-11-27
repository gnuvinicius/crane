package io.garage.manifest.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.garage.infra.entity.Environment;
import io.garage.infra.entity.InfrastructureResource;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyTypeEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.InfrastructureResourceSpec;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class InfrastructureResourceSpecApplier implements SpecApplier<InfrastructureResourceSpec> {

    private static final Logger log = LoggerFactory.getLogger(InfrastructureResourceSpecApplier.class);

    @Inject
    ObjectMapper jsonMapper;

    @Override
    public Class<InfrastructureResourceSpec> specType() {
        return InfrastructureResourceSpec.class;
    }

    @Override
    public ApplyResult apply(InfrastructureResourceSpec spec, ApplyContext context) {
        var resource = InfrastructureResource.findByName(spec.name());

        if (resource == null) {
            var entity = spec.toEntity(Environment.findByNameRequired(spec.environment()), jsonMapper);
            return ApplyResult.created(ManifestyTypeEnum.RESOURCE, entity.name);
        } else if (hasChanges(resource, spec)) {
            return ApplyResult.updated(ManifestyTypeEnum.RESOURCE, spec.name());
        } else {
            return ApplyResult.unchanged(ManifestyTypeEnum.RESOURCE, spec.name());
        }
    }

    private boolean hasChanges(Object resource, InfrastructureResourceSpec spec) {
        return false;
    }
}
