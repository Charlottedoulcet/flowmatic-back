package com.flowmatic.flowmatic_back.dto.response.quote;

import java.time.LocalDateTime;

import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

public record QuoteStatusHistoryResponse(QuoteStatus fromStatus, QuoteStatus toStatus, LocalDateTime changedAt,
    ChangedBy changedBy) {

  /** Public subset of a user: never the email or password hash. */
  public record ChangedBy(Long id, String firstName, String lastName) {
  }
}
