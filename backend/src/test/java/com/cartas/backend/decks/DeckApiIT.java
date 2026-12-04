package com.cartas.backend.decks;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MockMvc;

import com.cartas.backend.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DeckApiIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE deck_cards, decks CASCADE");
    }

    // Helper: creates one deck through the real API and returns its id.
    private String createDeck(String name) throws Exception {
        String body = mockMvc.perform(post("/api/decks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "%s", "format": "COMMANDER"}
                                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        // The id is the first UUID-shaped value in the response body.
        return body.replaceAll(".*\"id\"\\s*:\\s*\"([0-9a-f-]{36})\".*", "$1");
    }

    @Test
    void createDeckReturns201WithDeckBody() throws Exception {
        mockMvc.perform(post("/api/decks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Dinosaur Stomp", "format": "COMMANDER"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Dinosaur Stomp"))
                .andExpect(jsonPath("$.format").value("COMMANDER"))
                .andExpect(jsonPath("$.cards").isArray());
    }

    @Test
    void createDeckWithDuplicateNameDifferentCaseReturns400() throws Exception {
        createDeck("Dinosaur Stomp");

        mockMvc.perform(post("/api/decks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "dinosaur stomp", "format": "COMMANDER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("A deck named 'dinosaur stomp' already exists."));
    }

    @Test
    void createDeckWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post("/api/decks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "format": "COMMANDER"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void getDeckByIdReturnsTheDeck() throws Exception {
        String id = createDeck("Dinosaur Stomp");

        mockMvc.perform(get("/api/decks/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dinosaur Stomp"));
    }

    @Test
    void getUnknownDeckReturns404() throws Exception {
        mockMvc.perform(get("/api/decks/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void renameDeckChangesTheName() throws Exception {
        String id = createDeck("Dinosaur Stomp");

        mockMvc.perform(patch("/api/decks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Dragon Hoard"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dragon Hoard"));
    }

    @Test
    void deleteDeckRemovesIt() throws Exception {
        String id = createDeck("Dinosaur Stomp");

        mockMvc.perform(delete("/api/decks/{id}", id))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(get("/api/decks/{id}", id))
                .andExpect(status().isNotFound());
    }
}