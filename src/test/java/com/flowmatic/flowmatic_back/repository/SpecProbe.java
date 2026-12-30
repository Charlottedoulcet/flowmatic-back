package com.flowmatic.flowmatic_back.repository;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.flowmatic.flowmatic_back.entity.Quote;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;

/**
 * Runs a Specification against mocked Criteria objects so tests can verify which predicates it builds
 * without a database (none is available in the test classpath).
 */
@SuppressWarnings({ "unchecked", "rawtypes" })
public class SpecProbe {

  public final CriteriaBuilder cb = mock(CriteriaBuilder.class);
  public final Root<Quote> root = mock(Root.class);
  public final Path agencyId = mock(Path.class);
  public final Path createdById = mock(Path.class);
  public final Path status = mock(Path.class);
  /** field name -> lower(field) expression */
  public final java.util.Map<String, Expression<String>> lowered = new java.util.HashMap<>();

  public SpecProbe(Specification<Quote> spec) {
    Path agency = mock(Path.class);
    Path createdBy = mock(Path.class);
    lenient().when(root.get("agency")).thenReturn(agency);
    lenient().when(agency.get("id")).thenReturn(agencyId);
    lenient().when(root.get("createdBy")).thenReturn(createdBy);
    lenient().when(createdBy.get("id")).thenReturn(createdById);
    lenient().when(root.get("status")).thenReturn(status);
    for (String field : List.of("clientName", "clientEmail", "destination", "referenceNumber")) {
      Path p = mock(Path.class);
      Expression<String> lower = mock(Expression.class);
      lenient().when(root.get(field)).thenReturn(p);
      Expression<String> folded = mock(Expression.class);
      lenient().when(cb.function(eq("translate"), eq(String.class), eq(p), any(), any())).thenReturn((Expression) folded);
      lenient().when(cb.lower(folded)).thenReturn(lower);
      lowered.put(field, lower);
    }
    spec.toPredicate(root, mock(CriteriaQuery.class), cb);
  }
}
