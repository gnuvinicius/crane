package io.garage.manifest.service;

import io.garage.catalog.entity.Project;
import io.garage.exceptions.DomainException;
import io.garage.infra.entity.Environment;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyTypeEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.EnvironmentSpec;
import io.grpc.Status;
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
        Environment environment = Environment.findByName(spec.name());

        if (environment == null) {
            var entity = spec.toEntity(Project.findByNameRequired(spec.project()));
            return ApplyResult.created(ManifestyTypeEnum.EMVIRONMENT, entity.name);
        } else if (hasChanges(environment, spec)) {
            return ApplyResult.updated(ManifestyTypeEnum.EMVIRONMENT, spec.name());
        } else {
            return ApplyResult.unchanged(ManifestyTypeEnum.EMVIRONMENT, spec.name());
        }
    }

    private boolean hasChanges(Environment environment, EnvironmentSpec spec) {
        return !environment.awsAccountId.equals(spec.awsAccountId())
                || !environment.awsRegion.equals(spec.awsRegion())
                || !environment.project.name.equals(spec.project());
    }
}
