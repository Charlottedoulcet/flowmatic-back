package com.flowmatic.flowmatic_back.dto.request.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QuoteAccomodationRequest {

  @NotBlank(message = "Le nom de l'hébergement est obligatoire")
  @Size(max = 255, message = "Le nom de l'hébergement ne peut pas dépasser 255 caractères")
  private String name;

  @NotBlank(message = "La localisation est obligatoire")
  @Size(max = 255, message = "La localisation ne peut pas dépasser 255 caractères")
  private String location;

  @Size(max = 50, message = "La note ne peut pas dépasser 50 caractères")
  private String rating;
  @Size(max = 5000, message = "La description ne peut pas dépasser 5000 caractères")
  private String description;

  @NotNull(message = "L'ordre d'affichage est obligatoire")
  @Min(value = 1, message = "L'ordre d'affichage doit être >= 1")
  private Integer displayOrder;

}
