package com.flowmatic.flowmatic_back.dto.request.quote;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class QuoteDayRequest {

  @NotNull(message = "Le numéro de jour est obligatoire")
  @Min(value = 1, message = "Le numéro de jour doit être >= 1")
  private Integer dayNumber;

  @NotBlank(message = "La date est obligatoire")
  @Size(max = 100, message = "La date ne peut pas dépasser 100 caractères")
  private String date;

  @NotBlank(message = "Le titre du jour est obligatoire")
  @Size(max = 255, message = "Le titre du jour ne peut pas dépasser 255 caractères")
  private String title;

  @Size(max = 500, message = "Le résumé ne peut pas dépasser 500 caractères")
  private String summary;
  @Size(max = 255, message = "Le lieu de nuit ne peut pas dépasser 255 caractères")
  private String nightLocation;
  @Size(max = 5000, message = "La description ne peut pas dépasser 5000 caractères")
  private String description;
  @Size(max = 100, message = "La durée de transport ne peut pas dépasser 100 caractères")
  private String transportDuration;
  @Size(max = 255, message = "Le nom de l'hébergement ne peut pas dépasser 255 caractères")
  private String accommodationName;
  @Size(max = 255, message = "La localisation de l'hébergement ne peut pas dépasser 255 caractères")
  private String accommodationLocation;
  @Size(max = 255, message = "Le type de chambre ne peut pas dépasser 255 caractères")
  private String roomType;
  @Size(max = 500, message = "Les repas ne peuvent pas dépasser 500 caractères")
  private String meals;
  @Size(max = 5000, message = "Le champ « inclus dans la journée » ne peut pas dépasser 5000 caractères")
  private String includedInDay;

}
