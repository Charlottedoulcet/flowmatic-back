package com.flowmatic.flowmatic_back.dto.request.agency;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AgencyUpdateRequest {

  @Size(max = 500, message = "L'URL du logo ne peut pas dépasser 500 caractères")
  @Pattern(regexp = "^(|https://.+)$", message = "L'URL du logo doit commencer par https://")
  private String logoUrl;

  @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "La couleur principale doit être au format #RRGGBB")
  private String primaryColor;

  @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "La couleur secondaire doit être au format #RRGGBB")
  private String secondaryColor;

  @Size(max = 20000, message = "Les conditions générales ne peuvent pas dépasser 20 000 caractères")
  private String termsAndConditions;

}
