package io.garage.manifest.appliers;

import io.garage.auth.JwtServerInterceptor;
import io.garage.catalog.entity.Template;
import io.garage.exceptions.DomainException;
import io.garage.auth.ApplyContext;
import io.garage.manifest.model.TemplateSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@ApplicationScoped
public class TemplateSpecApplier implements SpecApplier<TemplateSpec> {

    private static final Logger log = LoggerFactory.getLogger(TemplateSpecApplier.class);
    private final ApplyContext ctx = JwtServerInterceptor.APPLY_CONTEXT_KEY.get();

    @Override
    public Class<TemplateSpec> specType() {
        return TemplateSpec.class;
    }

    @Override
    public void apply(List<TemplateSpec> specs) {
        specs.forEach(this::execute);
    }

    private void execute(TemplateSpec spec) {
        if (ctx.isAdmin()) {
            Template existing = Template.findByName(spec.name());

            if (existing == null) {
                Template entity = new Template(spec);
                entity.persistAndFlush();
            } else {
                existing.updateEntity(spec);
            }
        } else {
            throw new DomainException("apenas admin pode criar/atualizar templates");
        }
    }

}
