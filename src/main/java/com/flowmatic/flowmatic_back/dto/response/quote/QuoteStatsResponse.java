package com.flowmatic.flowmatic_back.dto.response.quote;

import java.math.BigDecimal;
import java.util.Map;

import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

public record QuoteStatsResponse(
    long total,
    Map<QuoteStatus, Long> countByStatus,
    Map<String, BigDecimal> revenueByCurrency) {
}
