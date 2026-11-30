package com.cartas.backend.decks.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.cartas.backend.decks.model.DeckFormat;

class DeckSizePolicyTest {

    private final DeckSizePolicy policy = new DeckSizePolicy();

    @Test
    void commanderAt99Passes() {
        policy.validateDeckSize(DeckFormat.COMMANDER, 99);
    }

    @Test
    void commanderAt100Passes() {
        policy.validateDeckSize(DeckFormat.COMMANDER, 100);
    }

    @Test
    void commanderAt101Throws400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> policy.validateDeckSize(DeckFormat.COMMANDER, 101));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Cannot have more than 100 cards in COMMANDER format.", ex.getReason());
    }

    @Test
    void standardAt60Passes() {
        policy.validateDeckSize(DeckFormat.STANDARD, 60);
    }

    @Test
    void standardAt61Passes() {
        policy.validateDeckSize(DeckFormat.STANDARD, 61);
    }

    @Test
    void standardAt150Passes() {
        policy.validateDeckSize(DeckFormat.STANDARD, 150);
    }

    @Test
    void pauperAt200Passes() {
        policy.validateDeckSize(DeckFormat.PAUPER, 200);
    }
}
