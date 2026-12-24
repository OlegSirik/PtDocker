package ru.pt.api.operations;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.operations.OperationCatalogResponse;
import ru.pt.api.dto.operations.OperationExecuteResponse;
import ru.pt.api.service.operations.OperationService;
import ru.pt.auth.security.UserDetailsImpl;

import java.util.Map;

/**
 * Отдельный Operations API. Не смешивается с CRUD Workbench.
 * URL: /api/v1/{tenantCode}/admin/operations
 */
@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/operations")
@SecurityRequirement(name = "bearerAuth")
public class OperationsController {

    private final OperationService operationService;

    public OperationsController(OperationService operationService) {
        this.operationService = operationService;
    }

    @GetMapping
    public OperationCatalogResponse catalog(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return operationService.catalog(user);
    }

    @GetMapping("/{operationId}")
    public Map<String, Object> definition(
            @PathVariable String tenantCode,
            @PathVariable String operationId,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return operationService.definition(user, operationId);
    }

    @PostMapping("/{operationId}")
    public ResponseEntity<OperationExecuteResponse> execute(
            @PathVariable String tenantCode,
            @PathVariable String operationId,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody(required = false) JsonNode input) {
        return ResponseEntity.ok(operationService.execute(user, operationId, input));
    }
}
