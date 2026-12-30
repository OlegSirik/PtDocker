package ru.pt.api.sales;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.pt.api.dto.exception.LlmUnavailableException;
import ru.pt.api.dto.llm.LlmAssistRequest;
import ru.pt.api.dto.llm.LlmAssistResponse;
import ru.pt.api.dto.product.Product;
import ru.pt.api.dto.product.ProductBundle;
import ru.pt.api.dto.product.ProductDocumentationDto;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.SimilarProductSearchRequest;
import ru.pt.api.dto.product.SimilarProductSearchResult;
import ru.pt.api.dto.product.PvCover;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ValidatorRule;
import ru.pt.api.http.OptimisticLockContext;
import ru.pt.api.security.SecuredController;
import ru.pt.api.service.product.LlmAssistantService;
import ru.pt.api.service.product.ProductBundleService;
import ru.pt.api.service.product.ProductService;
import ru.pt.product.service.SimilarProductSearchService;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.auth.security.UserDetailsImpl;

import java.util.List;

/**
 * Контроллер для управления продуктами.
 * Mutating version endpoints require {@code If-Match} (RFC 9110); responses carry {@code ETag}.
 *
 * URL Pattern: /api/v1/{tenantCode}/admin/products
 */
@RestController
@RequestMapping("/api/v1/{tenantCode}/admin/products")
@SecurityRequirement(name = "bearerAuth")
public class ProductController extends SecuredController {

    private final ProductService productService;
    private final ProductBundleService productBundleService;
    private final LlmAssistantService llmAssistantService;
    private final SimilarProductSearchService similarProductSearchService;

    public ProductController(
            ProductService productService,
            ProductBundleService productBundleService,
            LlmAssistantService llmAssistantService,
            SimilarProductSearchService similarProductSearchService,
            SecurityContextHelper securityContextHelper) {
        super(securityContextHelper);
        this.productService = productService;
        this.productBundleService = productBundleService;
        this.llmAssistantService = llmAssistantService;
        this.similarProductSearchService = similarProductSearchService;
    }

    @GetMapping
    public List<Product> list(
            @PathVariable String tenantCode,
            @RequestParam(required = false) Long insComp,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return productService.listSummaries(user.getTenantId(), insComp);
    }

    @PostMapping
    public ResponseEntity<ProductVersionModel> create(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody ProductVersionModel payload) {
        return ResponseEntity.ok(productService.create(user.getTenantId(), payload));
    }

    @GetMapping("/{productId}/versions/{versionNo}/bundle")
    public ResponseEntity<ProductBundle> exportBundle(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productBundleService.export(user.getTenantId(), productId, versionNo));
    }

    @PostMapping("/bundle")
    public ResponseEntity<ProductVersionModel> importBundle(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody ProductBundle payload) {
        return ResponseEntity.ok(productBundleService.importNew(user.getTenantId(), payload));
    }

    @PutMapping("/{productId}/versions/{versionNo}/bundle")
    public ResponseEntity<ProductVersionModel> replaceBundle(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ProductBundle payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productBundleService.replaceDev(user.getTenantId(), productId, versionNo, payload));
    }

    @GetMapping("/{accountId}")
    public List<Product> getProductsByAccountId(
            @PathVariable String tenantCode,
            @PathVariable String accountId,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return productService.getProductByAccountId(user.getTenantId(), accountId);
    }

    @GetMapping("/{productId}/versions/{versionNo}")
    public ResponseEntity<ProductVersionModel> getVersion(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productService.getVersion(user.getTenantId(), productId, versionNo));
    }

    /**
     * Search similar products using only published PROD snapshots visible to the current user.
     */
    @PostMapping("/search-similar")
    public ResponseEntity<List<SimilarProductSearchResult>> searchSimilarProducts(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @RequestBody SimilarProductSearchRequest request) {
        return ResponseEntity.ok(similarProductSearchService.searchSimilarProducts(user, request));
    }

    @PostMapping("/{productId}/versions/{versionNo}/cmd/create")
    public ResponseEntity<ProductVersionModel> createVersion(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productService.createVersionFrom(user.getTenantId(), productId, versionNo));
    }

    @PostMapping("/{productId}/versions/{versionNo}/cmd/publish")
    public ResponseEntity<ProductVersionModel> publishVersion(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestParam(value = "ignoreReview", defaultValue = "false") boolean ignoreReview,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        if (!ignoreReview) {
            try {
                llmAssistantService.reviewProductForProd(user.getTenantId(), productId, versionNo, user);
            } catch (LlmUnavailableException ignored) {
                // LLM не подключён — публикуем без ревью.
            }
        }
        return ResponseEntity.ok(productService.publishToProd(user.getTenantId(), productId, versionNo));
    }

    @PutMapping("/{productId}/versions/{versionNo}")
    public ResponseEntity<ProductVersionModel> updateVersion(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ProductVersionModel payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.updateVersion(user.getTenantId(), productId, versionNo, payload));
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId) {
        productService.softDeleteProduct(user.getTenantId(), productId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{productId}/versions/{versionNo}")
    public ResponseEntity<Void> deleteVersion(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        productService.deleteVersion(user.getTenantId(), productId, versionNo);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{productId}/versions/{versionNo}/packages")
    public ResponseEntity<ProductVersionModel> addPackage(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody PvPackage payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.addPackage(user.getTenantId(), productId, versionNo, payload));
    }

    @PutMapping("/{productId}/versions/{versionNo}/packages/{packageCode}")
    public ResponseEntity<ProductVersionModel> updatePackage(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("packageCode") String packageCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody PvPackage payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        payload.setCode(packageCode);
        return ResponseEntity.ok(productService.updatePackage(user.getTenantId(), productId, versionNo, payload));
    }

    @DeleteMapping("/{productId}/versions/{versionNo}/packages/{packageCode}")
    public ResponseEntity<ProductVersionModel> deletePackage(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("packageCode") String packageCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.deletePackage(user.getTenantId(), productId, versionNo, packageCode));
    }

    @PostMapping("/{productId}/versions/{versionNo}/packages/{packageCode}/covers")
    public ResponseEntity<ProductVersionModel> addCover(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("packageCode") String packageCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody PvCover payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.addCover(user.getTenantId(), productId, versionNo, packageCode, payload));
    }

    @PutMapping("/{productId}/versions/{versionNo}/packages/{packageCode}/covers/{coverCode}")
    public ResponseEntity<ProductVersionModel> updateCover(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("packageCode") String packageCode,
            @PathVariable("coverCode") String coverCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody PvCover payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        payload.setCode(coverCode);
        return ResponseEntity.ok(productService.updateCover(user.getTenantId(), productId, versionNo, packageCode, payload));
    }

    @DeleteMapping("/{productId}/versions/{versionNo}/packages/{packageCode}/covers/{coverCode}")
    public ResponseEntity<ProductVersionModel> deleteCover(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("packageCode") String packageCode,
            @PathVariable("coverCode") String coverCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.deleteCover(user.getTenantId(), productId, versionNo, packageCode, coverCode));
    }

    @PutMapping("/{productId}/versions/{versionNo}/vars/{varCode}")
    public ResponseEntity<ProductVersionModel> updateVar(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("varCode") String varCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody PvVar payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        payload.setVarCode(varCode);
        return ResponseEntity.ok(productService.updateVar(user.getTenantId(), productId, versionNo, payload));
    }

    @DeleteMapping("/{productId}/versions/{versionNo}/vars/{varCode}")
    public ResponseEntity<ProductVersionModel> deleteVar(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @PathVariable("varCode") String varCode,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.deleteVar(user.getTenantId(), productId, versionNo, varCode));
    }

    @PostMapping("/{productId}/versions/{versionNo}/validators")
    public ResponseEntity<ProductVersionModel> addValidator(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ValidatorRule payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.addValidator(user.getTenantId(), productId, versionNo, payload));
    }

    @PutMapping("/{productId}/versions/{versionNo}/validators")
    public ResponseEntity<ProductVersionModel> updateValidator(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ValidatorRule payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.updateValidator(user.getTenantId(), productId, versionNo, payload));
    }

    @DeleteMapping("/{productId}/versions/{versionNo}/validators")
    public ResponseEntity<ProductVersionModel> deleteValidator(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ValidatorRule payload) {
        OptimisticLockContext.bindIfMatch(ifMatch, true);
        return ResponseEntity.ok(productService.deleteValidator(user.getTenantId(), productId, versionNo, payload));
    }

    @GetMapping(value = "/{productId}/versions/{versionNo}/documentation")
    public ResponseEntity<ProductDocumentationDto> getDocumentation(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productService.generateDocumentation(user.getTenantId(), productId, versionNo));
    }

    @GetMapping(value = "/{productId}/versions/{versionNo}/example_quote", produces = "application/json")
    public ResponseEntity<String> getJsonExampleQuote(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productService.getJsonExampleQuote(user.getTenantId(), productId, versionNo));
    }

    @GetMapping(value = "/{productId}/versions/{versionNo}/example_save", produces = "application/json")
    public ResponseEntity<String> getJsonExampleSave(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable("productId") Long productId,
            @PathVariable("versionNo") Long versionNo) {
        return ResponseEntity.ok(productService.getJsonExampleSave(user.getTenantId(), productId, versionNo));
    }

    @GetMapping("/vars")
    public ResponseEntity<List<PvVar>> getPvVars(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user) {
        return ResponseEntity.ok(productService.getPvVars(user.getTenantId()));
    }

    @PostMapping("/{productId}/versions/{versionNo}/llm/assist")
    public ResponseEntity<LlmAssistResponse> llmAssist(
            @PathVariable String tenantCode,
            @AuthenticationPrincipal UserDetailsImpl user,
            @PathVariable Long productId,
            @PathVariable Long versionNo,
            @RequestBody LlmAssistRequest request) {
        request.setProductId(productId);
        request.setVersionNo(versionNo);
        return ResponseEntity.ok(llmAssistantService.assist(request, user));
    }
}
