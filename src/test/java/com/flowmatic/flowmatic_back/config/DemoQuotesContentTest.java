package com.flowmatic.flowmatic_back.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The demo is shown to people: no empty column or bare one-line day. */
class DemoQuotesContentTest {

  private static boolean filled(String value) {
    return value != null && !value.isBlank();
  }

  @Test
  void everyDayAndHotelIsDescribed() {
    DemoQuotes.all().forEach(demo -> {
      var quote = demo.request();
      assertTrue(quote.getTravelWishes().length() >= 250, quote.getTitle() + " wishes");
      quote.getDays().forEach(day -> {
        String where = quote.getTitle() + " J" + day.getDayNumber();
        assertTrue(filled(day.getSummary()) && day.getSummary().length() >= 45, where + " summary");
        assertTrue(filled(day.getDescription()) && day.getDescription().length() >= 300, where + " description");
        assertTrue(filled(day.getTransportDuration()), where + " transport");
        assertTrue(filled(day.getMeals()), where + " meals");
        assertTrue(filled(day.getIncludedInDay()), where + " included");
      });
      quote.getAccommodations()
          .forEach(stay -> assertTrue(filled(stay.getDescription()), stay.getName() + " description"));
    });
  }
}
