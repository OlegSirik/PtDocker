package ru.pt.api.service.product;

import ru.pt.api.dto.product.ProductSemanticDescription;
import ru.pt.api.dto.product.ProductVersionModel;

/**
 * Creates LLM-generated semantic descriptions for product configurations.
 * Persistence and lifecycle decisions belong to ProductService.
 */
public interface ProductSemanticService {

    /**
     * Generate a semantic profile from the complete product configuration
     * and its LOB context. Does not persist or mutate the product.
     */
    ProductSemanticDescription generate(Long tenantId, ProductVersionModel product);
}
