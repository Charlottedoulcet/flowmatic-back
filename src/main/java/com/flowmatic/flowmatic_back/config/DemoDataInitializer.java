package com.flowmatic.flowmatic_back.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.flowmatic.flowmatic_back.dto.request.agency.AgencyUpdateRequest;
import com.flowmatic.flowmatic_back.dto.request.auth.RegisterRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;
import com.flowmatic.flowmatic_back.repository.UserRepository;
import com.flowmatic.flowmatic_back.service.AgencyService;
import com.flowmatic.flowmatic_back.service.AuthService;
import com.flowmatic.flowmatic_back.service.ImageSearchService;
import com.flowmatic.flowmatic_back.service.QuoteService;

/**
 * Seeds a fictional agency and its quotes when {@code app.demo.enabled=true}.
 * Local demo only: the account below has a public password. Never enable it on a deployed instance.
 */
@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

  static final String EMAIL = "camille.demo@example.com";
  private static final String PASSWORD = "demo1234";

  private final UserRepository users;
  private final AuthService auth;
  private final AgencyService agencies;
  private final QuoteService quotes;
  private final ImageSearchService images;

  public DemoDataInitializer(UserRepository users, AuthService auth, AgencyService agencies, QuoteService quotes,
      ImageSearchService images) {
    this.users = users;
    this.auth = auth;
    this.agencies = agencies;
    this.quotes = quotes;
    this.images = images;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (users.existsByEmailIgnoreCase(EMAIL)) {
      log.info("Demo data already present, nothing to create");
      return;
    }
    createAgency();
    boolean photosAvailable = true;
    for (DemoQuotes.Demo demo : DemoQuotes.all()) {
      QuoteCreateRequest request = demo.request();
      if (photosAvailable) {
        try {
          images.search(demo.photoQuery(), 1).stream().findFirst()
              .ifPresent(image -> request.setCoverImageUrl(image.getUrl()));
        } catch (RuntimeException e) {
          // photos are optional: stop asking, each attempt on a dead service costs a timeout
          photosAvailable = false;
          log.warn("Cover photos unavailable, creating the quotes without them");
        }
      }
      Long id = quotes.createQuote(request, EMAIL).getId();
      // walk the real lifecycle, so the history looks like a real one
      for (QuoteStatus status : demo.statuses()) {
        quotes.updateStatus(id, status, EMAIL);
      }
    }
    log.info("Demo data created: log in with {}", EMAIL);
  }

  private void createAgency() {
    RegisterRequest register = new RegisterRequest();
    register.setAgencyName("Horizons Lointains");
    register.setFirstName("Camille");
    register.setLastName("Exemple");
    register.setEmail(EMAIL);
    register.setPassword(PASSWORD);
    auth.register(register);

    AgencyUpdateRequest branding = new AgencyUpdateRequest();
    branding.setPrimaryColor("#0F4C5C");
    branding.setSecondaryColor("#E36414");
    branding.setTermsAndConditions("""
        Conditions de vente (agence fictive, données de démonstration).
        Un acompte de 30 % confirme la réservation, le solde est dû 45 jours avant le départ.
        Annulation : acompte retenu jusqu'à 60 jours avant le départ, 100 % à moins de 30 jours.
        Passeport valable 6 mois après la date de retour. Assurance voyage fortement recommandée.""");
    agencies.updateAgency(branding, EMAIL);
  }
}
