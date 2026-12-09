package io.garage.manifest.appliers;

import io.garage.auth.JwtServerInterceptor;
import io.garage.catalog.entity.Project;
import io.garage.infra.entity.Environment;
import io.garage.auth.ApplyContext;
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
    public void apply(List<EnvironmentSpec> specs) {

        specs.forEach(this::execute);
    }

    private void execute(EnvironmentSpec spec) {
        Environment environment = Environment.findByName(spec.name());

        if (environment == null) {
            ApplyContext ctx = JwtServerInterceptor.APPLY_CONTEXT_KEY.get();

            var entity = spec.toEntity(Project.findByNameRequired(spec.project()));
            log.info("new environment {} created by {}", entity.name, ctx.username());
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
