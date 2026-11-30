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
  @Size(max = 100)
  private String date;

  @NotBlank(message = "Le titre du jour est obligatoire")
  @Size(max = 255)
  private String title;

  @Size(max = 500)
  private String summary;
  @Size(max = 255)
  private String nightLocation;
  private String description;
  @Size(max = 100)
  private String transportDuration;
  @Size(max = 255)
  private String accommodationName;
  @Size(max = 255)
  private String accommodationLocation;
  @Size(max = 255)
  private String roomType;
  @Size(max = 500)
  private String meals;
  private String includedInDay;

}
