package com.cartas.backend.decks.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.cartas.backend.decks.model.DeckFormat;

class CopyLimitPolicyTest {

    private final CopyLimitPolicy policy = new CopyLimitPolicy();

    @Test
    void commanderAtOnePasses() {
        policy.validateCopyLimit(DeckFormat.COMMANDER, false, 1);
    }

    @Test
    void commanderAtTwoThrows400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> policy.validateCopyLimit(DeckFormat.COMMANDER, false, 2));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Cannot have more than 1 copies of a card in COMMANDER format.", ex.getReason());
    }

    @Test
    void standardAtFourPasses() {
        policy.validateCopyLimit(DeckFormat.STANDARD, false, 4);
    }

    @Test
    void standardAtFiveThrows400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> policy.validateCopyLimit(DeckFormat.STANDARD, false, 5));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Cannot have more than 4 copies of a card in STANDARD format.", ex.getReason());
    }

    @Test
    void pauperAtFourPasses() {
        policy.validateCopyLimit(DeckFormat.PAUPER, false, 4);
    }

    @Test
    void pauperAtFiveThrows400() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> policy.validateCopyLimit(DeckFormat.PAUPER, false, 5));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Cannot have more than 4 copies of a card in PAUPER format.", ex.getReason());
    }

    @Test
    void commanderBasicLandAtTwoPasses() {
        policy.validateCopyLimit(DeckFormat.COMMANDER, true, 2);
    }

    @Test
    void commanderBasicLandAtTwentyPasses() {
        policy.validateCopyLimit(DeckFormat.COMMANDER, true, 20);
    }
}
