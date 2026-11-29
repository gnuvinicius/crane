package io.garage.manifest.dispatcher;

public record ApplyResult(
        ManifestyKindEnum kind,
        String name,
        ApplyStatusEnum status,
        String message
) {
    public static ApplyResult created(ManifestyKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.CREATED, "Resource created successfully");
    }

    public static ApplyResult updated(ManifestyKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.UPDATED, "Resource updated successfully");
    }

    public static ApplyResult unchanged(ManifestyKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.UNCHANGED, "No changes detected");
    }

    public static ApplyResult error(ManifestyKindEnum type, String name, String message) {
        return new ApplyResult(type, name, ApplyStatusEnum.ERROR, message);
    }
}
