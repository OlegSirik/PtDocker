package ru.pt.product.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import ru.pt.api.dto.auth.ProductRole;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.product.ProductSemanticDescription;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.SimilarProductSearchRequest;
import ru.pt.api.dto.product.SimilarProductSearchResult;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AuthZ;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.auth.service.AccountDataService;
import ru.pt.product.entity.ProductEntity;
import ru.pt.product.entity.ProductVersionEntity;
import ru.pt.product.repository.ProductVersionRepository;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Searches only published product snapshots and filters them by tenant,
 * LOB and effective product read permissions.
 *
 * Ranking is lexical token similarity over the LLM-generated semantic profile.
 * It is deliberately isolated so it can later be replaced by vector similarity
 * without changing the API or authorization rules.
 */
@Service
public class SimilarProductSearchService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;
    private static final Pattern TOKEN_SPLIT = Pattern.compile("[^\\p{L}\\p{N}]+");

    private final ProductVersionRepository productVersionRepository;
    private final AccountDataService accountDataService;
    private final AuthorizationService authorizationService;
    private final ObjectMapper objectMapper;

    public SimilarProductSearchService(
            ProductVersionRepository productVersionRepository,
            AccountDataService accountDataService,
            AuthorizationService authorizationService,
            ObjectMapper objectMapper) {
        this.productVersionRepository = productVersionRepository;
        this.accountDataService = accountDataService;
        this.authorizationService = authorizationService;
        this.objectMapper = objectMapper;
    }

    public List<SimilarProductSearchResult> searchSimilarProducts(
            AuthenticatedUser user,
            SimilarProductSearchRequest request) {
        if (user == null || user.getTenantId() == null) {
            throw new BadRequestException("Authenticated tenant is required");
        }
        if (request == null || request.getLob() == null || request.getLob().isBlank()) {
            throw new BadRequestException("lob is required");
        }
        if (request.getQuery() == null || request.getQuery().isBlank()) {
            throw new BadRequestException("query is required");
        }

        Long tenantId = user.getTenantId();
        String lob = request.getLob().trim();
        Set<String> queryTokens = tokens(request.getQuery());
        if (queryTokens.isEmpty()) {
            throw new BadRequestException("query must contain searchable text");
        }

        // Enforce tenant-level access before reading any candidate products.
        authorizationService.check(user, AuthZ.ResourceType.PRODUCT,
                null, tenantId, AuthZ.Action.LIST);

        // Product-level grants are independent from the generic role matrix.
        Set<Long> readableProductIds = accountDataService
                .getProductRolesByAccountIdRaw(user.getAccountId())
                .stream()
                .filter(role -> Objects.equals(role.tid(), tenantId))
                .filter(role -> Boolean.TRUE.equals(role.canRead()))
                .map(ProductRole::roleProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (readableProductIds.isEmpty()) {
            return List.of();
        }

        int limit = request.getLimit() == null ? DEFAULT_LIMIT
                : Math.max(1, Math.min(MAX_LIMIT, request.getLimit()));

        List<SimilarProductSearchResult> results = new ArrayList<>();
        for (Object[] row : productVersionRepository.findPublishedProductsByTenantAndLob(tenantId, lob)) {
            ProductEntity product = (ProductEntity) row[0];
            ProductVersionEntity version = (ProductVersionEntity) row[1];

            if (!readableProductIds.contains(product.getId())) {
                continue;
            }

            ProductVersionModel model;
            try {
                model = objectMapper.readValue(version.getProduct(), ProductVersionModel.class);
            } catch (Exception ex) {
                // A malformed historical snapshot must not break the entire search.
                continue;
            }

            ProductSemanticDescription semantic = model.getSemanticDescription();
            if (semantic == null || semantic.getSearchText() == null
                    || semantic.getSearchText().isBlank()) {
                continue;
            }

            double score = similarity(queryTokens, tokens(semanticText(semantic)));
            if (score <= 0) {
                continue;
            }

            SimilarProductSearchResult result = new SimilarProductSearchResult();
            result.setProductId(product.getId());
            result.setVersionNo(version.getVersionNo());
            result.setCode(product.getCode());
            result.setName(product.getName());
            result.setLob(product.getLob());
            result.setSimilarity(Math.round(score * 10000.0) / 100.0);
            result.setSemanticDescription(semantic);
            results.add(result);
        }

        results.sort(Comparator.comparingDouble(SimilarProductSearchResult::getSimilarity).reversed()
                .thenComparing(SimilarProductSearchResult::getCode,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return results.stream().limit(limit).toList();
    }

    private String semanticText(ProductSemanticDescription semantic) {
        StringBuilder text = new StringBuilder();
        append(text, semantic.getSearchText());
        append(text, semantic.getSummary());
        append(text, semantic.getInsuredObject());
        append(text, semantic.getPolicyholder());
        append(text, semantic.getCalculationModel());
        if (semantic.getCoverages() != null) semantic.getCoverages().forEach(v -> append(text, v));
        if (semantic.getExclusions() != null) semantic.getExclusions().forEach(v -> append(text, v));
        if (semantic.getTariffFactors() != null) semantic.getTariffFactors().forEach(v -> append(text, v));
        if (semantic.getFeatures() != null) semantic.getFeatures().forEach(v -> append(text, v));
        return text.toString();
    }

    private void append(StringBuilder target, String value) {
        if (value != null && !value.isBlank()) target.append(' ').append(value);
    }

    private Set<String> tokens(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .replace('ё', 'е');
        return Arrays.stream(TOKEN_SPLIT.split(normalized))
                .filter(token -> token.length() > 1)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** Jaccard score with a small coverage bonus for queries fully represented in a profile. */
    private double similarity(Set<String> query, Set<String> candidate) {
        if (candidate.isEmpty()) return 0;
        Set<String> intersection = new HashSet<>(query);
        intersection.retainAll(candidate);
        if (intersection.isEmpty()) return 0;
        Set<String> union = new HashSet<>(query);
        union.addAll(candidate);
        double jaccard = (double) intersection.size() / union.size();
        double queryCoverage = (double) intersection.size() / query.size();
        return 0.7 * jaccard + 0.3 * queryCoverage;
    }
}
