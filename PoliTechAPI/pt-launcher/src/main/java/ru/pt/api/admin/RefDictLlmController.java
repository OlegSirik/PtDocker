package ru.pt.api.admin;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.pt.api.dto.llm.LlmAssistResponse;
import ru.pt.api.dto.llm.LlmRefDictAssistRequest;
import ru.pt.api.dto.llm.LlmTaskType;
import ru.pt.api.service.product.LlmAssistantService;
import ru.pt.auth.security.UserDetailsImpl;

/**
 * LLM assist for tenant reference dictionaries.
 * URL: {@code POST /api/v1/{tenantCode}/admin/refdicts/llm/assist}
 */
@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/v1/{tenantCode}/admin/refdicts/llm")
public class RefDictLlmController {

    private final LlmAssistantService llmAssistantService;

    @PostMapping("/assist")
    @PreAuthorize("hasRole('PRODUCT_ADMIN') or hasRole('SYS_ADMIN')")
    public ResponseEntity<LlmAssistResponse> llmAssist(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody LlmRefDictAssistRequest request) {
        if (request == null) {
            request = new LlmRefDictAssistRequest();
        }
        request.setTaskType(LlmTaskType.REFDICT);
        return ResponseEntity.ok(llmAssistantService.assistRefdict(request, user));
    }
}
