package io.garage.manifest.service;

import io.garage.catalog.entity.Project;
import io.garage.infra.entity.Environment;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyKindEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.EnvironmentSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@ApplicationScoped
public class EnvironmentSpecApplier implements SpecApplier<EnvironmentSpec> {

    private static final Logger log = LoggerFactory.getLogger(EnvironmentSpecApplier.class);

    @Override
    public Class<EnvironmentSpec> specType() {
        return EnvironmentSpec.class;
    }

    @Override
    public void apply(List<EnvironmentSpec> specs, ApplyContext context) {
        specs.forEach(s -> execute(s, context));
    }

    private void execute(EnvironmentSpec spec, ApplyContext context) {
        Environment environment = Environment.findByName(spec.name());

        if (environment == null) {
            var entity = spec.toEntity(Project.findByNameRequired(spec.project()));
            log.info("new environment {} created by {}", entity.name, context.userEntity().username);
        } else if (hasChanges(environment, spec)) {
            environment.updateChanges(spec);
        }
    }

    private boolean hasChanges(Environment environment, EnvironmentSpec spec) {
        return !environment.awsAccountId.equals(spec.awsAccountId())
                || !environment.awsRegion.equals(spec.awsRegion())
                || !environment.project.name.equals(spec.project());
    }
}
