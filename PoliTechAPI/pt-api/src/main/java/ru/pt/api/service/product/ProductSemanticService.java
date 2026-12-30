package ru.pt.api.service.product;

import ru.pt.api.dto.product.ProductSemanticDescription;
import ru.pt.api.security.AuthenticatedUser;

/**
 * Generates and persists the semantic description of a product version.
 */
public interface ProductSemanticService {

    /**
     * Generate a semantic profile from the product configuration and save it
     * to the specified DEV version. PROD versions are immutable.
     */
    ProductSemanticDescription generateAndUpdate(
            Long tenantId,
            Long productId,
            Long versionNo,
            AuthenticatedUser user);

    /** Rebuild the semantic profile for an in-memory product snapshot without saving it. */
    ProductSemanticDescription generate(
            Long tenantId,
            ru.pt.api.dto.product.ProductVersionModel product,
            AuthenticatedUser user);
}
