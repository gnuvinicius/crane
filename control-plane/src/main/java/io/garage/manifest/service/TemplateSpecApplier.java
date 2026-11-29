package io.garage.manifest.service;

import io.garage.catalog.entity.Template;
import io.garage.exceptions.DomainException;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyKindEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.TemplateSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@ApplicationScoped
public class TemplateSpecApplier implements SpecApplier<TemplateSpec> {

    private static final Logger log = LoggerFactory.getLogger(TemplateSpecApplier.class);

    @Override
    public Class<TemplateSpec> specType() {
        return TemplateSpec.class;
    }

    @Override
    public void apply(List<TemplateSpec> specs, ApplyContext context) {
        specs.forEach(s -> execute(s, context));
    }

    private void execute(TemplateSpec spec, ApplyContext context) {
        if (context.isAdmin()) {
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
