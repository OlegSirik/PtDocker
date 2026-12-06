package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Продуктовые правила договора. Поля расширяются по мере появления новых правил. */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PvProductRules {
}
