package ru.pt.api.dto.auth;

import java.util.List;

public record Principal(
    Long id,
    String username,
    String tenantCode,
    String accountName,
    Long clientId,
    String clientName,
    String userRole,
    Boolean isDefault,
    Long accountId,
    Long actingAccountId,
    String accountPath,
    List<PrincipalAccount> accounts
) {}
