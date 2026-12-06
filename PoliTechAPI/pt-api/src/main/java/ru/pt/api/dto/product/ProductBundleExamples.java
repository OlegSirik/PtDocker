package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Сохранённые примеры котировки и полиса ({@code pt_product_tests}).
 * Узел {@code null} в JSON означает «очистить», отсутствие поля — «не менять».
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductBundleExamples {

    private JsonNode quote;
    private JsonNode policy;

    public JsonNode getQuote() {
        return quote;
    }

    public void setQuote(JsonNode quote) {
        this.quote = quote;
    }

    public JsonNode getPolicy() {
        return policy;
    }

    public void setPolicy(JsonNode policy) {
        this.policy = policy;
    }
}
