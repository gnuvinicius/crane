package io.garage.infra.entity;

public enum ResourceStatusEnum {
    PENDING,        // Solicitado pela CLI, aguardando execução
    PROVISIONING,   // Terraform em execução
    READY,          // Recurso criado com sucesso
    FAILED,         // Falha no provisionamento
    DESTROYING,     // Exclusão em andamento
    DELETING,
    DESTROYED       // Recurso removido
}
