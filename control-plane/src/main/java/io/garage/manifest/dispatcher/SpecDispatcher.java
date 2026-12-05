package io.garage.manifest.dispatcher;

import io.garage.auth.User;
import io.garage.auth.UserRoleEnum;
import io.garage.manifest.model.Spec;
import io.grpc.Status;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@ApplicationScoped
public class SpecDispatcher {

    private final Map<Class<? extends Spec>, SpecApplier<?>> appliers;

    @Inject
    public SpecDispatcher(Instance<SpecApplier<?>> applierInstances) {
        this.appliers = applierInstances.stream()
                .collect(Collectors.toMap(SpecApplier::specType, Function.identity()));
    }

    public void dispatch(List<Spec> specs, ApplyContext context) {
        if (!specs.isEmpty()) {
            Spec spec = specs.getFirst();
            SpecApplier<?> applier = appliers.get(spec.getClass());
            if (applier == null) {
                throw Status.UNIMPLEMENTED
                        .withDescription("No applier registered for spec: " + spec.getClass().getSimpleName())
                        .asRuntimeException();
            }

            applier.applyRaw(specs, context);
        }
    }
}
