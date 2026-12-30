package com.flowmatic.flowmatic_back.repository;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.flowmatic.flowmatic_back.entity.Quote;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

public final class QuoteSpecifications {

  private static final char ESC = '\\';
  private static final String[] TEXT_FIELDS = { "clientName", "clientEmail", "destination", "referenceNumber" };

  // Accent folding with PostgreSQL's built-in translate() (no extension): ACCENTED[i] becomes PLAIN[i]. The combining
  // marks at the end of ACCENTED have no counterpart, so translate() deletes them (decomposed text, e.g. from PDFs).
  // The column and the search term go through the same SQL expression, so they cannot be normalized differently.
  private static final String LOWER_LETTERS = "àáâãäåāăąçćčďèéêëēėęěğìíîïīįñńňòóôõöōőřśşšťùúûüūůűųýÿźżž";
  private static final String LETTERS = LOWER_LETTERS + LOWER_LETTERS.toUpperCase(Locale.ROOT);
  private static final String ACCENTED = LETTERS + "łŁ"
      + "\u0300\u0301\u0302\u0303\u0304\u0306\u0307\u0308\u030A\u030B\u030C\u0327\u0328";
  // ł has no decomposition, hence added by hand.
  private static final String PLAIN = Normalizer.normalize(LETTERS, Normalizer.Form.NFD).replaceAll("\\p{M}", "") + "lL";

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
        Expression<String> pattern = fold(cb, cb.literal("%" + escape(text.trim()) + "%"));
        Predicate[] any = new Predicate[TEXT_FIELDS.length];
        for (int i = 0; i < TEXT_FIELDS.length; i++) {
          any[i] = cb.like(fold(cb, root.get(TEXT_FIELDS[i])), pattern, ESC);
        }
        all.add(cb.or(any));
      }
      return cb.and(all.toArray(new Predicate[0]));
    };
  }

  private static Expression<String> fold(CriteriaBuilder cb, Expression<String> field) {
    return cb.lower(cb.function("translate", String.class, field, cb.literal(ACCENTED), cb.literal(PLAIN)));
  }

  private static String escape(String s) {
    return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
