package io.garage.manifest.dispatcher;

public record ApplyResult(
        ManifestKindEnum kind,
        String name,
        ApplyStatusEnum status,
        String message
) {
    public static ApplyResult created(ManifestKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.CREATED, "Resource created successfully");
    }

    public static ApplyResult updated(ManifestKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.UPDATED, "Resource updated successfully");
    }

    public static ApplyResult unchanged(ManifestKindEnum kind, String name) {
        return new ApplyResult(kind, name, ApplyStatusEnum.UNCHANGED, "No changes detected");
    }

    public static ApplyResult error(ManifestKindEnum type, String name, String message) {
        return new ApplyResult(type, name, ApplyStatusEnum.ERROR, message);
    }
}
