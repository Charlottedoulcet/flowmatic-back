package com.flowmatic.flowmatic_back.service;

import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteUpdateRequest;
import com.flowmatic.flowmatic_back.dto.response.PagedResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteListResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatsResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import com.flowmatic.flowmatic_back.dto.response.quote.QuoteStatusHistoryResponse;
import java.util.List;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

public interface QuoteService {

  public PagedResponse<QuoteListResponse> search(String userEmail, QuoteStatus status, String q, String scope,
      int page, int size);

  public QuoteStatsResponse getStats(String userEmail, String scope);

  public QuoteListResponse updateStatus(Long quoteId, QuoteStatus newStatus, String userEmail);

  public QuoteResponse createQuote(QuoteCreateRequest request, String userEmail);

  public QuoteResponse getQuoteById(Long id, String userEmail);

  public QuoteResponse updateQuote(Long id, QuoteUpdateRequest request, String userEmail);

  public void deleteQuote(Long id, String userEmail);

  public List<QuoteStatusHistoryResponse> getHistory(Long id, String userEmail);

}
