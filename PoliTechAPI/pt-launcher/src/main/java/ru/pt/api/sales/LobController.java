package ru.pt.api.sales;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import org.springframework.http.HttpStatus;

import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.llm.LlmAssistRequest;
import ru.pt.api.dto.llm.LlmAssistResponse;
import ru.pt.api.dto.llm.LlmLobAssistRequest;
import ru.pt.api.dto.product.LobExtensionAttributeRequest;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.service.product.LlmAssistantService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.UserDetailsImpl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Контроллер для управления LOB (Line of Business)
 * Доступен только для SYS_ADMIN
 *
 * URL Pattern: /api/v1/{tenantCode}/admin/lobs
 * tenantCode: pt, vsk, msg
 */
@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/lobs")
@SecurityRequirement(name = "bearerAuth")

public class LobController {

    private final LobService lobService;
    private final LlmAssistantService llmAssistantService;
    private final SchemaService schemaService;

    public LobController(
            LobService lobService,
            LlmAssistantService llmAssistantService,
            SchemaService schemaService) {
        this.lobService = lobService;
        this.llmAssistantService = llmAssistantService;
        this.schemaService = schemaService;
    }

    // get /admin/lobs return id, Code, Name from repository
    @GetMapping
    public List<LobModel> listLobs(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {

        return lobService.listActiveSummaries(user.getTenantId());
    }

    /**
     * CRUD расширяемых атрибутов только в {@code mpVars} LOB (не в {@code mt_attribute_def}).
     */
    @GetMapping("/{lobId}/attributes")
    public List<LobVar> listExtensionAttributes(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("lobId") Long lobId) {
        return lobService.listExtensionAttributes(user.getTenantId(), lobId);
    }

    @PostMapping("/{lobId}/attributes")
    public ResponseEntity<LobVar> createExtensionAttribute(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("lobId") Long lobId,
            @RequestBody LobExtensionAttributeRequest request) {
        LobVar created = lobService.createExtensionAttribute(user.getTenantId(), lobId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{lobId}/attributes/{attrId}")
    public ResponseEntity<LobVar> updateExtensionAttribute(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("lobId") Long lobId,
            @PathVariable("attrId") Long attrId,
            @RequestBody LobExtensionAttributeRequest request) {
        return ResponseEntity.ok(
                lobService.updateExtensionAttribute(user.getTenantId(), lobId, attrId, request));
    }

    @DeleteMapping("/{lobId}/attributes/{attrId}")
    public ResponseEntity<Void> deleteExtensionAttribute(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("lobId") Long lobId,
            @PathVariable("attrId") Long attrId) {
        lobService.deleteExtensionAttribute(user.getTenantId(), lobId, attrId);
        return ResponseEntity.noContent().build();
    }

    // get /admin/lobs/{lob_code} returns json
    @GetMapping("/{id}")
    public ResponseEntity<LobModel> getByCode(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("id") String id) {
        
        LobModel lob;
        try {
            Long lobId = Long.parseLong(id);
            lob = lobService.getById(user.getTenantId(), lobId);
        } catch (NumberFormatException e) {
            lob = lobService.getByCode(user.getTenantId(), id);
        }
        
        if (lob == null) {
            throw new NotFoundException("Lob " + id + " не найден");
        }
        
        return ResponseEntity.ok(lob);
    }

    // post /admin/lobs insert new record
    @PostMapping
    public ResponseEntity<LobModel> createLob(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody LobModel payload) {
       
        LobModel created = lobService.create(user.getTenantId(), payload);
        return ResponseEntity.ok(created);
    }

    // put /admin/lobs/{lob_code} replace json, fix name and mpCode/id rules
    @PutMapping("/{id}")
    public ResponseEntity<LobModel> updateLob(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("id") Long id,
            @RequestBody LobModel payload) {

        if (payload.getId() == null || !id.equals(payload.getId())) {
            throw new BadRequestException("ID in path must match payload ID");
        }
        
        return ResponseEntity.ok(lobService.update(user.getTenantId(), payload));
    }

    // delete /admin/lobs/{lob_code} soft delete
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLob(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("id") Long id) {
        
        boolean deleted = lobService.softDeleteById(user.getTenantId(), id);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    // get /admin/lobs/example returns json example
    @GetMapping("/{code}/example")
    public ResponseEntity<String> getJsonExample(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("code") String code) {

        LobModel lob = lobService.getByCode(user.getTenantId(), code);
        if (lob == null) {
            return ResponseEntity.notFound().build();
        }

        Map<String, String> varValues = new HashMap<>();
        if (lob.getMpVars() != null) {
            for (LobVar var : lob.getMpVars()) {
                if (var.getIsDeleted()) {
                    continue;
                }
                String path = var.getVarPath();
                if (path == null || path.isBlank()) {
                    continue;
                }
                String value = var.getVarValue();
                varValues.put(path.trim(), value != null ? value : "");
            }
        }

        String jsonExample = varValues.isEmpty()
                ? schemaService.getAttributesMetadataJson(user.getTenantId(), SchemaService.INSURANCE_CONTRACT)
                : schemaService.getAttributesMetadataJson(
                        user.getTenantId(), SchemaService.INSURANCE_CONTRACT, varValues);
        return ResponseEntity.ok(jsonExample);
    }

    @PostMapping("/{code}/llm/assist")
    public ResponseEntity<LlmAssistResponse> llmAssist(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("code") String code,
            @RequestBody LlmLobAssistRequest request) {
        request.setLobCode(code);
        return ResponseEntity.ok(llmAssistantService.assistLob(request, user));
    }


}


