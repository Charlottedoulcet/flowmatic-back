package com.flowmatic.flowmatic_back.service;

import com.flowmatic.flowmatic_back.dto.response.share.PublicQuoteResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkCreatedResponse;
import com.flowmatic.flowmatic_back.dto.response.share.ShareLinkStatusResponse;

public interface QuoteShareService {

  /** Revokes the quote's previous links and creates a new one. expiresInDays null means 30. */
  ShareLinkCreatedResponse create(Long quoteId, Integer expiresInDays, String userEmail);

  ShareLinkStatusResponse getStatus(Long quoteId, String userEmail);

  /** Idempotent: no active link is not an error. */
  void revoke(Long quoteId, String userEmail);

  /** Unknown, malformed, expired and revoked tokens and cancelled quotes all fail with the same exception. */
  PublicQuoteResponse getPublicQuote(String token);
}
