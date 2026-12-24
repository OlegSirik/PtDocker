package ru.pt.api.service.operations;

import com.fasterxml.jackson.databind.JsonNode;
import ru.pt.api.dto.operations.OperationCatalogResponse;
import ru.pt.api.dto.operations.OperationExecuteResponse;
import ru.pt.api.security.AuthenticatedUser;

import java.util.Map;

/**
 * Каталог и исполнение бизнес-операций платформы.
 * MCP и внутренний агент вызывают этот контракт; Workbench CRUD не затрагивается.
 */
public interface OperationService {

    OperationCatalogResponse catalog(AuthenticatedUser user);

    Map<String, Object> definition(AuthenticatedUser user, String operationId);

    OperationExecuteResponse execute(AuthenticatedUser user, String operationId, JsonNode input);
}
