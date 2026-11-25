package io.garage.manifest.service;

import io.garage.catalog.entity.Template;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyTypeEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.TemplateSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ApplicationScoped
public class TemplateSpecApplier implements SpecApplier<TemplateSpec> {

    private static final Logger log = LoggerFactory.getLogger(TemplateSpecApplier.class);

    @Override
    public Class<TemplateSpec> specType() {
        return TemplateSpec.class;
    }

    @Override
    public ApplyResult apply(TemplateSpec spec, ApplyContext context) {
        if (context.isAdmin()) {
            Template existing = Template.findByName(spec.name());

            if (existing == null) {
                Template entity = new Template(spec);
                entity.persistAndFlush();
                return ApplyResult.created(ManifestyTypeEnum.TEMPLATE, spec.name());
            } else {
                return ApplyResult.updated(ManifestyTypeEnum.TEMPLATE, spec.name());
            }
        } else {
               log.info("apenas admins podem criar/atualizar templates");
               return ApplyResult.unchanged(ManifestyTypeEnum.TEMPLATE, spec.name());
        }
    }

}
