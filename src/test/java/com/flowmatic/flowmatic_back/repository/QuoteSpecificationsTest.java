package com.flowmatic.flowmatic_back.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyChar;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;

import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

class QuoteSpecificationsTest {

  @Test
  void alwaysFiltersOnAgency_evenWithoutOtherCriteria() {
    SpecProbe p = new SpecProbe(QuoteSpecifications.search(7L, null, null, null));

    verify(p.cb).equal(p.agencyId, 7L);
    verify(p.cb, never()).equal(eq(p.status), any(Object.class));
    verify(p.cb, never()).equal(eq(p.createdById), any(Object.class));
    verify(p.cb, never()).or(any(Predicate[].class));
  }

  @Test
  void statusAndCreator_areAddedOnlyWhenGiven() {
    SpecProbe p = new SpecProbe(QuoteSpecifications.search(7L, 3L, QuoteStatus.PAID, null));

    verify(p.cb).equal(p.agencyId, 7L);
    verify(p.cb).equal(p.createdById, 3L);
    verify(p.cb).equal(p.status, QuoteStatus.PAID);
  }

  @Test
  void text_isCaseInsensitiveContainsOnFourFieldsOrCombined() {
    SpecProbe p = new SpecProbe(QuoteSpecifications.search(7L, null, null, "  PaRis "));

    for (String field : new String[] { "clientName", "clientEmail", "destination", "referenceNumber" }) {
      verify(p.cb).like(eq(p.lowered.get(field)), ArgumentMatchers.<Expression<String>>any(), eq('\\'));
    }
    verify(p.cb).literal("%PaRis%"); // trimmed; case and accents are folded in SQL, like the columns
    ArgumentCaptor<Predicate[]> or = ArgumentCaptor.forClass(Predicate[].class);
    verify(p.cb).or(or.capture());
    assertThat(or.getValue()).hasSize(4);
    verify(p.cb).equal(p.agencyId, 7L);
  }

  @Test
  void text_escapesLikeWildcards() {
    SpecProbe p = new SpecProbe(QuoteSpecifications.search(7L, null, null, "50%_a\\b"));

    verify(p.cb).literal("%50\\%\\_a\\\\b%");
  }

  @Test
  void blankText_isIgnored() {
    SpecProbe p = new SpecProbe(QuoteSpecifications.search(7L, null, null, "   "));

    verify(p.cb, never()).like(ArgumentMatchers.<Expression<String>>any(), ArgumentMatchers.<Expression<String>>any(), anyChar());
  }
}
