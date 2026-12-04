package com.cartas.backend.decks;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.cartas.backend.TestcontainersConfiguration;
import com.cartas.backend.scryfall.dto.ScryfallLookupResult;
import com.cartas.backend.scryfall.service.ScryfallCardLookupService;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DeckCardApiIT {

        private static final UUID PANTLAZA_ID = UUID.fromString("150a35f8-bbdc-4f6e-98e3-3bd6a3b8154a");
        private static final UUID PANTLAZA_ORACLE = UUID.fromString("b828ba28-e98d-498b-9ab4-d4aa7143e407");
        private static final UUID SOL_RING_ID = UUID.fromString("fc817e07-c1f3-469f-9cf7-0945dea7400f");
        private static final UUID SOL_RING_ORACLE = UUID.fromString("6ad8011d-3471-4369-9d68-b264cc027487");
        private static final UUID JACE_ID = UUID.fromString("c8817585-0d32-4d56-9142-0d29512e86a9");
        private static final UUID JACE_ORACLE = UUID.randomUUID();

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @MockitoBean
        private ScryfallCardLookupService lookupService;

        @BeforeEach
        void setUp() {
                jdbcTemplate.execute("TRUNCATE TABLE deck_cards, decks CASCADE");

                when(lookupService.lookupCard(PANTLAZA_ID)).thenReturn(new ScryfallLookupResult(
                                PANTLAZA_ORACLE, "Legendary Creature — Dinosaur",
                                "Whenever Pantlaza enters, discover X."));
                when(lookupService.lookupCard(SOL_RING_ID)).thenReturn(new ScryfallLookupResult(
                                SOL_RING_ORACLE, "Artifact", "{T}: Add {C}{C}."));
                when(lookupService.lookupCard(JACE_ID)).thenReturn(new ScryfallLookupResult(
                                JACE_ORACLE, "Legendary Planeswalker — Jace", ""));
        }

        private String createDeck(String name) throws Exception {
                String body = mockMvc.perform(post("/api/decks")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"name": "%s", "format": "COMMANDER"}
                                                """.formatted(name)))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getContentAsString();
                return body.replaceAll(".*\"id\"\\s*:\\s*\"([0-9a-f-]{36})\".*", "$1");
        }

        @Test
        void addCardDerivesOracleIdFromTheLookup() throws Exception {
                String deckId = createDeck("Dinosaur Stomp");

                // The request carries ONLY the scryfall id (decision 13): the oracle id
                // in the response can only have come from the lookup.
                mockMvc.perform(post("/api/decks/{deckId}/cards", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"scryfallId": "%s", "quantity": 1}
                                                """.formatted(SOL_RING_ID)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.cards[0].scryfallId").value(SOL_RING_ID.toString()))
                                .andExpect(jsonPath("$.cards[0].oracleId").value(SOL_RING_ORACLE.toString()))
                                .andExpect(jsonPath("$.cards[0].quantity").value(1));
        }

        @Test
        void addCardBeyondTheCopyLimitReturns400() throws Exception {
                String deckId = createDeck("Dinosaur Stomp");
                String addSolRing = """
                                {"scryfallId": "%s", "quantity": 1}
                                """.formatted(SOL_RING_ID);

                mockMvc.perform(post("/api/decks/{deckId}/cards", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(addSolRing))
                                .andExpect(status().isOk());

                mockMvc.perform(post("/api/decks/{deckId}/cards", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(addSolRing))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.detail")
                                                .value("Cannot have more than 1 copies of a card in COMMANDER format."));
        }

    @Test
    void setCommanderWithAnEligibleCardSucceeds() throws Exception {
        String deckId = createDeck("Dinosaur Stomp");

        mockMvc.perform(put("/api/decks/{id}/commander", deckId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"commanderScryfallId": "%s"}
                                """.formatted(PANTLAZA_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commanderScryfallId").value(PANTLAZA_ID.toString()));
    }

        @Test
        void addCardMatchingTheCommanderOracleIsRejected() throws Exception {
                UUID otherPantlazaPrinting = UUID.fromString("7d3f2f10-3b6a-4f3c-9f6e-2c1a5b8d04e9");
                when(lookupService.lookupCard(otherPantlazaPrinting)).thenReturn(new ScryfallLookupResult(
                                PANTLAZA_ORACLE, "Legendary Creature — Dinosaur",
                                "Whenever Pantlaza enters, discover X."));

                String deckId = createDeck("Dinosaur Stomp");
                mockMvc.perform(put("/api/decks/{id}/commander", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"commanderScryfallId": "%s"}
                                                """.formatted(PANTLAZA_ID)))
                                .andExpect(status().isOk());

                mockMvc.perform(post("/api/decks/{deckId}/cards", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"scryfallId": "%s", "quantity": 1}
                                                """.formatted(otherPantlazaPrinting)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.detail")
                                                .value("Card is already set as the commander of this deck."));
        }

        @Test
        void setCommanderWithANonEligibleCardReturns400() throws Exception {
                String deckId = createDeck("Dinosaur Stomp");

                mockMvc.perform(put("/api/decks/{id}/commander", deckId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"commanderScryfallId": "%s"}
                                                """.formatted(JACE_ID)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.detail").value(
                                                "Commander must be a legendary creature or the oracle text mentions this can be a commander."));
        }
}