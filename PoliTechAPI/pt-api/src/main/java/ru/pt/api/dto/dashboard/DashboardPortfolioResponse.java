package ru.pt.api.dto.dashboard;

import java.util.List;

public record DashboardPortfolioResponse(
    List<DashboardPortfolioPoint> points
) {
}
