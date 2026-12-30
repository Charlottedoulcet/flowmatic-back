package com.flowmatic.flowmatic_back.dto.request.share;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class ShareLinkCreateRequest {

  /** Null means 30 days. */
  @Min(value = 1, message = "La durée de validité doit être comprise entre 1 et 365 jours")
  @Max(value = 365, message = "La durée de validité doit être comprise entre 1 et 365 jours")
  private Integer expiresInDays;
}
