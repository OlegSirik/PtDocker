package ru.pt.api.operations;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.operations.ProductAgentRequest;
import ru.pt.api.dto.operations.ProductAgentResponse;
import ru.pt.api.service.operations.ProductAgentService;
import ru.pt.auth.security.UserDetailsImpl;

/**
 * Внутренний агент Workbench. Браузер MCP не вызывает.
 * URL: /api/v1/{tenantCode}/admin/products/agent
 */
@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/products")
@SecurityRequirement(name = "bearerAuth")
public class ProductAgentController {

    private final ProductAgentService productAgentService;

    public ProductAgentController(ProductAgentService productAgentService) {
        this.productAgentService = productAgentService;
    }

    @PostMapping("/agent")
    public ProductAgentResponse chat(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody ProductAgentRequest request) {
        return productAgentService.chat(user, request);
    }
}
