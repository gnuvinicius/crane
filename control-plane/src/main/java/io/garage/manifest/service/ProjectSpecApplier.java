package io.garage.manifest.service;

import io.garage.catalog.entity.Project;
import io.garage.catalog.entity.Template;
import io.garage.manifest.dispatcher.ApplyContext;
import io.garage.manifest.dispatcher.ApplyResult;
import io.garage.manifest.dispatcher.ManifestyKindEnum;
import io.garage.manifest.dispatcher.SpecApplier;
import io.garage.manifest.model.ProjectSpec;
import jakarta.enterprise.context.ApplicationScoped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

@ApplicationScoped
public class ProjectSpecApplier implements SpecApplier<ProjectSpec> {

    private static final Logger log = LoggerFactory.getLogger(ProjectSpecApplier.class);

    @Override
    public Class<ProjectSpec> specType() {
        return ProjectSpec.class;
    }

    @Override
    public void apply(List<ProjectSpec> specs, ApplyContext context) {
        specs.forEach(s -> execute(s, context));
    }

    private void execute(ProjectSpec spec, ApplyContext context) {
        Project existing = Project.findByName(spec.name());
        Template template = Template.findByName(spec.template());

        if (existing == null) {
            Project entity = spec.toEntity(template, context.userEntity());
            log.info("new project {} created by {}", entity.name, context.userEntity().username);
        } else if (existChanges(existing, spec)) {
            spec.updateEntity(existing, template, context.userEntity());
        }
    }

    private boolean existChanges(Project entity, ProjectSpec spec) {
        return !entity.name.equals(spec.name())
                || !entity.description.equals(spec.description())
                || !entity.templateUsed.name.equals(spec.template())
                || !entity.repositoryUrl.equals(spec.repositoryUrl());
    }
}
