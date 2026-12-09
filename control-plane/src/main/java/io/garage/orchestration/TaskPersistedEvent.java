package io.garage.orchestration;

import java.util.List;

public record TaskPersistedEvent(List<Long> tasksId) {}
