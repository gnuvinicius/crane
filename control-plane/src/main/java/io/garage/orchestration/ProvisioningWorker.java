package io.garage.orchestration;

import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.inject.Inject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;

@ApplicationScoped
public class ProvisioningWorker {

    private static final Logger log = LoggerFactory.getLogger(ProvisioningWorker.class);

    @Inject
    TaskRunnerService service;

    void onTaskCommited(@Observes(during = TransactionPhase.AFTER_SUCCESS) TaskPersistedEvent event) {
        CompletableFuture.runAsync(
                () -> service.executeTasks(event.tasksId()),
                Infrastructure.getDefaultWorkerPool()
        );
    }
}
