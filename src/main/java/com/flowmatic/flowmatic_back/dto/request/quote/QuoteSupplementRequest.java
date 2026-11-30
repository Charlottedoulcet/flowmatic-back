package com.flowmatic.flowmatic_back.dto.request.quote;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QuoteSupplementRequest {

  @NotBlank(message = "La description est obligatoire")
  @Size(max = 500, message = "La description ne peut pas dépasser 500 caractères")
  private String description;

  @DecimalMax(value = "99999999.99", message = "Le prix par personne ne peut pas dépasser 99 999 999,99")
  @DecimalMin(value = "0", message = "Le prix par personne ne peut pas être négatif")
  private BigDecimal pricePerPerson;

  @DecimalMax(value = "99999999.99", message = "Le prix total ne peut pas dépasser 99 999 999,99")
  @DecimalMin(value = "0", message = "Le prix total ne peut pas être négatif")
  private BigDecimal totalPrice;

  @Pattern(regexp = "[A-Z]{3}", message = "La devise doit comporter 3 lettres majuscules (ex. EUR)")
  private String currency = "EUR";
}
