package com.cartas.backend.decks.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.cartas.backend.decks.controller.dto.DeckCardResponse;
import com.cartas.backend.decks.controller.dto.DeckResponse;
import com.cartas.backend.decks.model.DeckFormat;
import com.cartas.backend.entity.DeckCardEntity;
import com.cartas.backend.entity.DeckEntity;

class DeckMapperTest {

    @Test
    void mapsDeckFieldsAndCards() throws ReflectiveOperationException {
        UUID deckId = UUID.randomUUID();
        UUID commanderScryfallId = UUID.randomUUID();
        UUID firstScryfallId = UUID.randomUUID();
        UUID firstOracleId = UUID.randomUUID();
        UUID secondScryfallId = UUID.randomUUID();
        UUID secondOracleId = UUID.randomUUID();

        DeckEntity deck = new DeckEntity("Dinosaur Deck");
        setDeckId(deck, deckId);
        deck.setFormat(DeckFormat.COMMANDER);
        deck.setCommanderScryfallId(commanderScryfallId);
        deck.addCard(new DeckCardEntity(firstScryfallId, firstOracleId, 2));
        deck.addCard(new DeckCardEntity(secondScryfallId, secondOracleId, 1));

        DeckResponse response = DeckMapper.toResponse(deck);

        assertEquals(deckId, response.id());
        assertEquals("Dinosaur Deck", response.name());
        assertEquals(DeckFormat.COMMANDER, response.format());
        assertEquals(commanderScryfallId, response.commanderScryfallId());
        assertEquals(2, response.cards().size());

        DeckCardResponse firstCard = response.cards().get(0);
        assertEquals(firstScryfallId, firstCard.scryfallId());
        assertEquals(firstOracleId, firstCard.oracleId());
        assertEquals(2, firstCard.quantity());

        DeckCardResponse secondCard = response.cards().get(1);
        assertEquals(secondScryfallId, secondCard.scryfallId());
        assertEquals(secondOracleId, secondCard.oracleId());
        assertEquals(1, secondCard.quantity());
    }

    @Test
    void mapsDeckWithoutCardsOrCommander() {
        DeckEntity deck = new DeckEntity("Empty Deck");

        DeckResponse response = DeckMapper.toResponse(deck);

        assertTrue(response.cards().isEmpty());
        assertNull(response.commanderScryfallId());
    }

    private static void setDeckId(DeckEntity deck, UUID id) throws ReflectiveOperationException {
        Field idField = DeckEntity.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(deck, id);
    }
}
