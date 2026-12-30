package com.flowmatic.flowmatic_back.config;

import static com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.CANCELLED;
import static com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.PAID;
import static com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.SENT;
import static com.flowmatic.flowmatic_back.entity.enums.QuoteStatus.SIGNED;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.flowmatic.flowmatic_back.dto.request.quote.PaymentConditionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteAccomodationRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteCreateRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteDayRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteInclusionRequest;
import com.flowmatic.flowmatic_back.dto.request.quote.QuoteSupplementRequest;
import com.flowmatic.flowmatic_back.entity.enums.QuoteStatus;

/** Fictional quotes used by {@link DemoDataInitializer}. People, emails and hotels are invented. */
final class DemoQuotes {

  record Demo(QuoteCreateRequest request, String photoQuery, List<QuoteStatus> statuses) {
  }

  private record Day(String title, String city, String hotel) {
  }

  private DemoQuotes() {
  }

  static List<Demo> all() {
    return List.of(
        quote1(),
        quote2(),
        quote3(),
        quote4(),
        quote5(),
        quote6(),
        quote7(),
        quote8(),
        quote9(),
        quote10(),
        quote11(),
        quote12());
  }


  private static Demo quote1() {
    QuoteCreateRequest r = base("Japon entre temples et néons", "Famille Martin", "martin.famille@example.com", 4,
        "Japon", LocalDate.of(2027, 4, 3), "3890", "EUR",
        "Premier voyage au Japon avec deux adolescents : culture, mangas et une nuit en ryokan.");
    details(r, "Atelier de cuisine japonaise", "85",
        new Day("Arrivée à Tokyo", "Tokyo", "Hôtel Sakura Shinjuku"),
        new Day("Tokyo, tradition et modernité", "Tokyo", "Hôtel Sakura Shinjuku"),
        new Day("Hakone et le mont Fuji", "Hakone", "Ryokan Yama no Yu"),
        new Day("Kyoto en shinkansen", "Kyoto", "Machiya Gion"),
        new Day("Sanctuaires de Kyoto", "Kyoto", "Machiya Gion"),
        new Day("Nara et départ d'Osaka", "Osaka", "Hôtel Dotonbori"));
    return new Demo(r, "Kyoto temple autumn", List.of(SENT, SIGNED, PAID));
  }


  private static Demo quote2() {
    QuoteCreateRequest r = base("Safari et plages de Zanzibar", "Sophie et Julien Bernard", "bernard.duo@example.com", 2,
        "Tanzanie", LocalDate.of(2027, 7, 10), "4650", "EUR",
        "Voyage de noces : animaux, puis quelques jours au calme au bord de la mer.");
    details(r, "Survol du Serengeti en montgolfière", "540",
        new Day("Arrivée à Arusha", "Arusha", "Arusha Coffee Lodge"),
        new Day("Parc du Tarangire", "Tarangire", "Tarangire Tented Camp"),
        new Day("Cratère du Ngorongoro", "Karatu", "Ngorongoro Farm House"),
        new Day("Plaines du Serengeti", "Serengeti", "Serengeti Wilderness Camp"),
        new Day("Envol pour Zanzibar", "Nungwi", "Nungwi Beach Resort"),
        new Day("Stone Town et épices", "Nungwi", "Nungwi Beach Resort"));
    return new Demo(r, "Serengeti safari elephants", List.of(SENT, SIGNED));
  }


  private static Demo quote3() {
    QuoteCreateRequest r = base("Islande, terre de glace et de feu", "Marc Dubois", "marc.dubois@example.com", 2,
        "Islande", LocalDate.of(2027, 6, 15), "2980", "EUR",
        "Autotour sur la route circulaire, randonnées faciles et sources chaudes.");
    details(r, "Randonnée sur glacier avec guide", "120",
        new Day("Reykjavik", "Reykjavik", "Hôtel Laugavegur"),
        new Day("Cercle d'or", "Selfoss", "Guesthouse Hvita"),
        new Day("Côte sud", "Vik", "Hôtel Reynisfjara"),
        new Day("Lagon glaciaire", "Hofn", "Guesthouse Vatnajokull"),
        new Day("Retour et lagon bleu", "Reykjavik", "Hôtel Laugavegur"));
    return new Demo(r, "Iceland waterfall landscape", List.of(SENT));
  }


  private static Demo quote4() {
    QuoteCreateRequest r = base("Pérou, sur les traces des Incas", "Association Les Randonneurs du Lac", "bureau.randonneurs@example.com", 10,
        "Pérou", LocalDate.of(2027, 5, 8), "3420", "EUR",
        "Groupe de marcheurs, acclimatation progressive et hébergements confortables.");
    details(r, "Ascension du Huayna Picchu", "65",
        new Day("Arrivée à Lima", "Lima", "Casa Miraflores"),
        new Day("Arequipa", "Arequipa", "Hôtel La Merced"),
        new Day("Canyon de Colca", "Chivay", "Colca Lodge"),
        new Day("Lac Titicaca", "Puno", "Posada del Lago"),
        new Day("Cuzco", "Cuzco", "Hôtel San Blas"),
        new Day("Vallée sacrée", "Ollantaytambo", "Albergue del Valle"),
        new Day("Machu Picchu", "Cuzco", "Hôtel San Blas"));
    return new Demo(r, "Machu Picchu Peru", List.of(SENT, SIGNED, PAID));
  }


  private static Demo quote5() {
    QuoteCreateRequest r = base("Les couleurs du Rajasthan", "Isabelle Moreau", "isabelle.moreau@example.com", 2,
        "Inde", LocalDate.of(2027, 11, 2), "2450", "EUR",
        "Palais, marchés et hôtels de charme, avec un chauffeur francophone si possible.");
    details(r, "Cours de cuisine chez l'habitant", "40",
        new Day("Arrivée à Delhi", "Delhi", "Haveli Old Delhi"),
        new Day("Mandawa", "Mandawa", "Mandawa Haveli"),
        new Day("Jodhpur la bleue", "Jodhpur", "Pal Guest Palace"),
        new Day("Udaipur et ses lacs", "Udaipur", "Lake View Heritage"),
        new Day("Jaipur la rose", "Jaipur", "Samode Haveli"),
        new Day("Agra et le Taj Mahal", "Agra", "Hôtel Mumtaz"));
    return new Demo(r, "Jaipur palace India", List.of());
  }


  private static Demo quote6() {
    QuoteCreateRequest r = base("Road trip dans l'Ouest américain", "Famille Leroy", "leroy.family@example.com", 5,
        "États-Unis", LocalDate.of(2027, 8, 1), "3750", "USD",
        "Grands parcs nationaux en minivan, motels avec piscine pour les enfants.");
    details(r, "Survol du Grand Canyon en hélicoptère", "310",
        new Day("Los Angeles", "Los Angeles", "Santa Monica Inn"),
        new Day("Las Vegas", "Las Vegas", "Desert Palms Resort"),
        new Day("Zion", "Springdale", "Zion Canyon Lodge"),
        new Day("Monument Valley", "Kayenta", "Valley View Lodge"),
        new Day("Grand Canyon", "Tusayan", "Canyon Plaza"));
    return new Demo(r, "Monument Valley road", List.of(SENT, CANCELLED));
  }


  private static Demo quote7() {
    QuoteCreateRequest r = base("Vietnam du Nord au Sud", "Claire Fontaine", "claire.fontaine@example.com", 3,
        "Vietnam", LocalDate.of(2027, 2, 20), "2190", "EUR",
        "Rythme tranquille, cuisine locale et une nuit sur la baie.");
    details(r, "Massage et spa à Hoi An", "35",
        new Day("Hanoï", "Hanoï", "Hôtel du Vieux Quartier"),
        new Day("Baie d'Halong", "Halong", "Jonque L'Émeraude"),
        new Day("Hué", "Hué", "Pilgrimage Village"),
        new Day("Hoi An", "Hoi An", "Riverside Garden"),
        new Day("Delta du Mékong", "Can Tho", "Mekong Eco Lodge"));
    return new Demo(r, "Halong Bay Vietnam", List.of(SENT, SIGNED));
  }


  private static Demo quote8() {
    QuoteCreateRequest r = base("Escapade à Lisbonne", "Thomas Petit", "thomas.petit@example.com", 2,
        "Portugal", LocalDate.of(2027, 3, 12), "690", "EUR",
        "Long week-end : azulejos, fado et pastéis de nata.");
    details(r, "Dégustation de vins à Setúbal", "70",
        new Day("Alfama", "Lisbonne", "Palácio Alfama"),
        new Day("Belém", "Lisbonne", "Palácio Alfama"),
        new Day("Sintra", "Lisbonne", "Palácio Alfama"));
    return new Demo(r, "Lisbon tram old town", List.of(SENT, SIGNED, PAID));
  }


  private static Demo quote9() {
    QuoteCreateRequest r = base("Canada, l'été indien", "Nathalie et Paul Girard", "girard.voyage@example.com", 2,
        "Canada", LocalDate.of(2027, 9, 28), "3150", "CAD",
        "Couleurs d'automne, observation des baleines et auberges en bois.");
    details(r, "Survol en hydravion", "160",
        new Day("Montréal", "Montréal", "Auberge du Plateau"),
        new Day("Mauricie", "Saint-Alexis", "Pourvoirie du Lac Blanc"),
        new Day("Québec", "Québec", "Manoir Sainte-Anne"),
        new Day("Tadoussac", "Tadoussac", "Hôtel de la Baie"),
        new Day("Charlevoix", "Baie-Saint-Paul", "La Grange de Charlevoix"));
    return new Demo(r, "Quebec autumn forest lake", List.of(SENT));
  }


  private static Demo quote10() {
    QuoteCreateRequest r = base("Maroc, des médinas au désert", "Lycée Victor-Hugo (classe de terminale)", "voyages.lycee@example.com", 24,
        "Maroc", LocalDate.of(2027, 4, 18), "780", "EUR",
        "Voyage scolaire : histoire, géographie et une nuit sous les étoiles.");
    details(r, "Atelier de poterie", "18",
        new Day("Marrakech", "Marrakech", "Riad Al Nakhil"),
        new Day("Aït-ben-Haddou", "Ouarzazate", "Kasbah Tifoultoute"),
        new Day("Désert de Merzouga", "Merzouga", "Bivouac Erg Chebbi"),
        new Day("Fès", "Fès", "Riad Bab Boujloud"));
    return new Demo(r, "Sahara desert dunes Morocco", List.of());
  }


  private static Demo quote11() {
    QuoteCreateRequest r = base("Norvège, fjords et aurores", "Hélène Rousseau", "helene.rousseau@example.com", 1,
        "Norvège", LocalDate.of(2027, 1, 23), "2640", "CHF",
        "Voyage en solo, photographie d'aurores boréales.");
    details(r, "Sortie en traîneau à chiens", "190",
        new Day("Bergen", "Bergen", "Bryggen Hotel"),
        new Day("Nærøyfjord", "Flam", "Fretheim Lodge"),
        new Day("Tromsø", "Tromsø", "Arctic Harbour"),
        new Day("Chasse aux aurores", "Tromsø", "Arctic Harbour"));
    return new Demo(r, "Norway fjord northern lights", List.of(CANCELLED));
  }


  private static Demo quote12() {
    QuoteCreateRequest r = base("Croatie, îles de l'Adriatique", "Antoine et Léa Mercier", "mercier.al@example.com", 2,
        "Croatie", LocalDate.of(2027, 6, 5), "1580", "EUR",
        "Ferries entre les îles, criques tranquilles et vieilles pierres.");
    details(r, "Kayak autour des remparts", "55",
        new Day("Split", "Split", "Villa Diocletian"),
        new Day("Hvar", "Hvar", "Hôtel Lavanda"),
        new Day("Korčula", "Korčula", "Kula Guesthouse"),
        new Day("Dubrovnik", "Dubrovnik", "Villa Lapad"));
    return new Demo(r, "Dubrovnik old town sea", List.of(SENT));
  }


  private static QuoteCreateRequest base(String title, String client, String email, int participants,
      String destination, LocalDate start, String price, String currency, String wishes) {
    QuoteCreateRequest r = new QuoteCreateRequest();
    r.setTitle(title);
    r.setClientName(client);
    r.setClientEmail(email);
    r.setParticipantCount(participants);
    r.setDestination(destination);
    r.setStartDate(start);
    r.setPricePerPerson(new BigDecimal(price));
    r.setCurrency(currency);
    r.setTravelWishes(wishes);
    return r;
  }

  private static void details(QuoteCreateRequest r, String supplement, String supplementPrice, Day... program) {
    r.setEndDate(r.getStartDate().plusDays(program.length - 1L));

    List<QuoteDayRequest> days = new ArrayList<>();
    List<QuoteAccomodationRequest> stays = new ArrayList<>();
    for (int i = 0; i < program.length; i++) {
      Day day = program[i];
      QuoteDayRequest d = new QuoteDayRequest();
      d.setDayNumber(i + 1);
      d.setDate(r.getStartDate().plusDays(i).toString());
      d.setTitle(day.title());
      d.setNightLocation(day.city());
      String[] text = DemoProgram.day(r.getTitle(), i);
      d.setSummary(text[0]);
      d.setDescription(text[1]);
      d.setTransportDuration(text[2]);
      d.setMeals(text[3]);
      d.setIncludedInDay(text[4]);
      d.setAccommodationName(day.hotel());
      d.setAccommodationLocation(day.city());
      d.setRoomType(roomType(r.getParticipantCount()));
      days.add(d);

      if (stays.stream().noneMatch(s -> s.getName().equals(day.hotel()))) {
        QuoteAccomodationRequest stay = new QuoteAccomodationRequest();
        stay.setName(day.hotel());
        stay.setLocation(day.city());
        stay.setDescription(DemoProgram.hotel(day.hotel()));
        stay.setRating("4 étoiles");
        stay.setDisplayOrder(stays.size() + 1);
        stays.add(stay);
      }
    }
    r.setDays(days);
    r.setAccommodations(stays);

    r.setInclusions(List.of(
        inclusion("Vols internationaux aller-retour", true),
        inclusion("Hébergement avec petit-déjeuner", true),
        inclusion("Transferts et transports sur place", true),
        inclusion("Assurance voyage", false),
        inclusion("Repas non mentionnés et pourboires", false)));
    r.setPaymentConditions(List.of(
        payment("Acompte à la réservation", "30", "À la signature du devis"),
        payment("Solde du voyage", "70", "45 jours avant le départ")));

    QuoteSupplementRequest extra = new QuoteSupplementRequest();
    extra.setDescription(supplement);
    extra.setPricePerPerson(new BigDecimal(supplementPrice));
    extra.setTotalPrice(new BigDecimal(supplementPrice).multiply(BigDecimal.valueOf(r.getParticipantCount())));
    extra.setCurrency(r.getCurrency());
    r.setSupplements(List.of(extra));
  }

  private static String roomType(int participants) {
    if (participants == 1) {
      return "Chambre individuelle";
    }
    return participants > 8 ? "Chambres partagées" : "Chambre double";
  }

  private static QuoteInclusionRequest inclusion(String description, boolean included) {
    QuoteInclusionRequest i = new QuoteInclusionRequest();
    i.setDescription(description);
    i.setIncluded(included);
    return i;
  }

  private static PaymentConditionRequest payment(String description, String percentage, String due) {
    PaymentConditionRequest p = new PaymentConditionRequest();
    p.setDescription(description);
    p.setPercentage(new BigDecimal(percentage));
    p.setDueDateDescription(due);
    return p;
  }
}
