package io.garage.manifest.appliers;

import io.garage.auth.JwtServerInterceptor;
import io.garage.auth.User;
import io.garage.catalog.entity.Project;
import io.garage.catalog.entity.Template;
import io.garage.auth.ApplyContext;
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
    public void apply(List<ProjectSpec> specs) {

        specs.forEach(this::execute);
    }

    private void execute(ProjectSpec spec) {
        Project existing = Project.findByName(spec.name());
        Template template = Template.findByName(spec.template());
        ApplyContext ctx = JwtServerInterceptor.APPLY_CONTEXT_KEY.get();
        User user = User.findByRequired(ctx.userId());

        if (existing == null) {
            Project entity = spec.toEntity(template, user);
            log.info("new project {} created by {}", entity.name, user.username);
        } else if (existChanges(existing, spec)) {
            spec.updateEntity(existing, template, user);
        }
    }

    private boolean existChanges(Project entity, ProjectSpec spec) {
        return !entity.name.equals(spec.name())
                || !entity.description.equals(spec.description())
                || !entity.templateUsed.name.equals(spec.template())
                || !entity.repositoryUrl.equals(spec.repositoryUrl());
    }
}
