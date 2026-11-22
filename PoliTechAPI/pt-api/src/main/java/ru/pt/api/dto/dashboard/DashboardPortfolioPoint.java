package ru.pt.api.dto.dashboard;

import java.math.BigDecimal;

public record DashboardPortfolioPoint(
    Long id,
    String name,
    String nodeType,
    long salesCount,
    BigDecimal totalSales,
    BigDecimal agentCommission
) {
}
