package com.flowmatic.flowmatic_back.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

import com.flowmatic.flowmatic_back.dto.response.quote.QuoteResponse;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.AgencyService;
import com.flowmatic.flowmatic_back.service.AuthService;
import com.flowmatic.flowmatic_back.service.ImageSearchService;
import com.flowmatic.flowmatic_back.service.QuoteService;

class DemoDataPhotoTest {

  @Test
  void stopsLookingForPhotosAfterTheFirstFailure() {
    ImageSearchService images = mock(ImageSearchService.class);
    when(images.search(anyString(), anyInt())).thenThrow(new RuntimeException("unreachable"));
    QuoteService quotes = mock(QuoteService.class);
    when(quotes.createQuote(any(), anyString())).thenReturn(mock(QuoteResponse.class));

    new DemoDataInitializer(mock(UserRepository.class), mock(AuthService.class), mock(AgencyService.class), quotes,
        images).run(new DefaultApplicationArguments());

    verify(images, times(1)).search(anyString(), anyInt());
    verify(quotes, times(12)).createQuote(any(), anyString());
  }
}
