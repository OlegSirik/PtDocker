package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import ru.pt.api.dto.rules.RuleDto;

import java.util.ArrayList;
import java.util.List;

/**
 * Продукт вместе с калькуляторами, тарифными таблицами, тестовыми примерами
 * и CEL-правилами продукта и пакетов.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductBundle {

    private ProductVersionModel product;
    private List<ProductBundleCalculator> calculators = new ArrayList<>();
    private ProductBundleExamples examples;
    /** ACTIVE правила scope PRODUCT и PACKAGE. {@code null} при загрузке — не менять правила. */
    private List<RuleDto> celRules;

    public ProductVersionModel getProduct() {
        return product;
    }

    public void setProduct(ProductVersionModel product) {
        this.product = product;
    }

    public List<ProductBundleCalculator> getCalculators() {
        return calculators;
    }

    public void setCalculators(List<ProductBundleCalculator> calculators) {
        this.calculators = calculators != null ? calculators : new ArrayList<>();
    }

    public ProductBundleExamples getExamples() {
        return examples;
    }

    public void setExamples(ProductBundleExamples examples) {
        this.examples = examples;
    }

    public List<RuleDto> getCelRules() {
        return celRules;
    }

    public void setCelRules(List<RuleDto> celRules) {
        this.celRules = celRules;
    }
}
