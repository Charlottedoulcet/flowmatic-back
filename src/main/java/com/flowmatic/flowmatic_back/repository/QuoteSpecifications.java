package com.flowmatic.flowmatic_back.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

import jakarta.persistence.criteria.Predicate;

public final class QuoteSpecifications {

  private static final char ESC = '\\';
  private static final String[] TEXT_FIELDS = { "clientName", "clientEmail", "destination", "referenceNumber" };

  private QuoteSpecifications() {
  }

  /** agencyId is mandatory (multi-tenant isolation); every other criterion is optional. */
  public static Specification<Quote> search(Long agencyId, Long createdById, QuoteStatus status, String text) {
    return (root, query, cb) -> {
      List<Predicate> all = new ArrayList<>();
      all.add(cb.equal(root.get("agency").get("id"), agencyId));
      if (createdById != null) {
        all.add(cb.equal(root.get("createdBy").get("id"), createdById));
      }
      if (status != null) {
        all.add(cb.equal(root.get("status"), status));
      }
      if (text != null && !text.isBlank()) {
        String pattern = "%" + escape(text.trim().toLowerCase(Locale.ROOT)) + "%";
        Predicate[] any = new Predicate[TEXT_FIELDS.length];
        for (int i = 0; i < TEXT_FIELDS.length; i++) {
          any[i] = cb.like(cb.lower(root.get(TEXT_FIELDS[i])), pattern, ESC);
        }
        all.add(cb.or(any));
      }
      return cb.and(all.toArray(new Predicate[0]));
    };
  }

  private static String escape(String s) {
    return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
