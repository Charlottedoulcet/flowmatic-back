package com.flowmatic.flowmatic_back.dto.request.quote;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QuoteSupplementRequest {

  @NotBlank(message = "La description est obligatoire")
  @Size(max = 500)
  private String description;

  private BigDecimal pricePerPerson;

  private BigDecimal totalPrice;

  @Size(max = 3)
  private String currency = "EUR";
}
