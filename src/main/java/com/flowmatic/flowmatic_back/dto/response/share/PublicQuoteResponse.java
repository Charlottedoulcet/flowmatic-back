package com.flowmatic.flowmatic_back.dto.response.share;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.flowmatic.flowmatic_back.entity.Quote;

/**
 * What the client-facing preview shows, and nothing else. Every field is copied by hand in {@link #from}: no ids,
 * no status, no client email, no creator, no agency id. A new entity field is invisible here until added on purpose.
 */
public record PublicQuoteResponse(AgencyView agency, QuoteView quote, Instant validUntil) {

  public record AgencyView(String name, String logoUrl, String primaryColor, String secondaryColor,
      String termsAndConditions) {
  }

  public record QuoteView(String title, String clientName, String referenceNumber, Integer participantCount,
      String destination, String travelWishes, LocalDate startDate, LocalDate endDate, BigDecimal pricePerPerson,
      String currency, String coverImageUrl, List<DayView> days, List<AccommodationView> accommodations,
      List<InclusionView> inclusions, List<SupplementView> supplements,
      List<PaymentConditionView> paymentConditions) {
  }

  public record DayView(Integer dayNumber, String date, String title, String summary, String nightLocation,
      String description, String transportDuration, String accommodationName, String accommodationLocation,
      String roomType, String meals, String includedInDay) {
  }

  public record AccommodationView(String name, String location, String rating, String description) {
  }

  public record InclusionView(String description, Boolean included) {
  }

  public record SupplementView(String description, BigDecimal pricePerPerson, BigDecimal totalPrice,
      String currency) {
  }

  public record PaymentConditionView(String description, BigDecimal percentage, String dueDateDescription) {
  }

  /** Must run inside the transaction that loaded the quote (lazy collections). */
  public static PublicQuoteResponse from(Quote q, Instant validUntil) {
    var a = q.getAgency();
    return new PublicQuoteResponse(
        new AgencyView(a.getName(), a.getLogoUrl(), a.getPrimaryColor(), a.getSecondaryColor(),
            a.getTermsAndConditions()),
        new QuoteView(q.getTitle(), q.getClientName(), q.getReferenceNumber(), q.getParticipantCount(),
            q.getDestination(), q.getTravelWishes(), q.getStartDate(), q.getEndDate(), q.getPricePerPerson(),
            q.getCurrency(), q.getCoverImageUrl(),
            q.getDays().stream().map(d -> new DayView(d.getDayNumber(), d.getDate(), d.getTitle(), d.getSummary(),
                d.getNightLocation(), d.getDescription(), d.getTransportDuration(), d.getAccommodationName(),
                d.getAccommodationLocation(), d.getRoomType(), d.getMeals(), d.getIncludedInDay())).toList(),
            q.getAccommodations().stream().map(x -> new AccommodationView(x.getName(), x.getLocation(),
                x.getRating(), x.getDescription())).toList(),
            q.getInclusions().stream().map(i -> new InclusionView(i.getDescription(), i.getIncluded())).toList(),
            q.getSupplements().stream().map(s -> new SupplementView(s.getDescription(), s.getPricePerPerson(),
                s.getTotalPrice(), s.getCurrency())).toList(),
            q.getPaymentConditions().stream().map(p -> new PaymentConditionView(p.getDescription(),
                p.getPercentage(), p.getDueDateDescription())).toList()),
        validUntil);
  }
}
