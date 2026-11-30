package com.flowmatic.flowmatic_back.dto.request.quote;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Fields and rules shared by create and update, so the two cannot drift apart.
 * Size limits match the DB column lengths of Quote and its children.
 */
@Data
@NoArgsConstructor
public abstract class QuoteRequestBase {

  @NotBlank(message = "Le titre est obligatoire")
  @Size(max = 255, message = "Le titre ne peut pas dépasser 255 caractères")
  private String title;

  @NotBlank(message = "Le nom du client est obligatoire")
  @Size(max = 255, message = "Le nom du client ne peut pas dépasser 255 caractères")
  private String clientName;

  @Email(message = "L'adresse e-mail du client est invalide")
  @Size(max = 255, message = "L'e-mail du client ne peut pas dépasser 255 caractères")
  private String clientEmail;

  @NotNull(message = "Le nombre de participants est obligatoire")
  @Positive(message = "Le nombre de participants doit être > 0")
  private Integer participantCount;

  @NotBlank(message = "La destination est obligatoire")
  @Size(max = 255, message = "La destination ne peut pas dépasser 255 caractères")
  private String destination;

  @Size(max = 5000, message = "Les souhaits de voyage ne peut pas dépasser 5000 caractères")
  private String travelWishes;

  @NotNull(message = "La date de départ est obligatoire")
  private LocalDate startDate;

  @NotNull(message = "La date de retour est obligatoire")
  private LocalDate endDate;

  @NotNull(message = "Le prix par personne est obligatoire")
  @Positive(message = "Le prix doit être > 0")
  @DecimalMax(value = "99999999.99", message = "Le prix ne peut pas dépasser 99 999 999,99")
  private BigDecimal pricePerPerson;

  @NotBlank(message = "La devise est obligatoire")
  @Pattern(regexp = "[A-Z]{3}", message = "La devise doit comporter 3 lettres majuscules (ex. EUR)")
  private String currency = "EUR";

  @Size(max = 500, message = "L'URL de l'image ne peut pas dépasser 500 caractères")
  @Pattern(regexp = "^(|https://.+)$", message = "L'URL de l'image doit commencer par https://")
  private String coverImageUrl;

  @Size(max = 60, message = "60 jours maximum")
  private List<@NotNull(message = "Un élément de la liste est vide") @Valid QuoteDayRequest> days;

  @Size(max = 60, message = "60 inclusions maximum")
  private List<@NotNull(message = "Un élément de la liste est vide") @Valid QuoteInclusionRequest> inclusions;

  @Size(max = 60, message = "60 conditions de paiement maximum")
  private List<@NotNull(message = "Un élément de la liste est vide") @Valid PaymentConditionRequest> paymentConditions;

  @Size(max = 60, message = "60 suppléments maximum")
  private List<@NotNull(message = "Un élément de la liste est vide") @Valid QuoteSupplementRequest> supplements;

  @Size(max = 60, message = "60 hébergements maximum")
  private List<@NotNull(message = "Un élément de la liste est vide") @Valid QuoteAccomodationRequest> accommodations;

  @JsonIgnore
  @AssertTrue(message = "La date de retour doit être postérieure ou égale à la date de départ")
  public boolean isEndDateOnOrAfterStartDate() {
    return startDate == null || endDate == null || !endDate.isBefore(startDate);
  }

  @JsonIgnore
  @AssertTrue(message = "La somme des pourcentages des conditions de paiement ne peut pas dépasser 100")
  public boolean isPaymentConditionPercentagesWithinHundred() {
    if (paymentConditions == null) {
      return true;
    }
    BigDecimal total = paymentConditions.stream()
        .filter(p -> p != null && p.getPercentage() != null)
        .map(PaymentConditionRequest::getPercentage)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
    return total.compareTo(new BigDecimal("100")) <= 0;
  }

  @JsonIgnore
  @AssertTrue(message = "Deux jours ne peuvent pas avoir le même numéro")
  public boolean isDayNumbersUnique() {
    if (days == null) {
      return true;
    }
    List<Integer> numbers = days.stream().filter(d -> d != null && d.getDayNumber() != null)
        .map(QuoteDayRequest::getDayNumber).toList();
    return numbers.size() == new java.util.HashSet<>(numbers).size();
  }
}
