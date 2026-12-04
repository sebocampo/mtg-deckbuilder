package com.cartas.backend.decks.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import com.cartas.backend.decks.exception.DeckNotFoundException;
import com.cartas.backend.entity.DeckEntity;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DeckRepositoryTest {

    @Autowired
    private DeckRepository deckRepository;

    @Test
    void existsByNameIgnoreCaseMatchesDifferentCase() {
        deckRepository.save(new DeckEntity("Dinosaur Stomp"));

        assertTrue(deckRepository.existsByNameIgnoreCase("dinosaur stomp"));
    }

    @Test
    void existsByNameIgnoreCaseIsFalseForUnknownName() {
        assertFalse(deckRepository.existsByNameIgnoreCase("No Such Deck"));
    }

    @Test
    void existsByNameIgnoreCaseAndIdNotIgnoresTheDeckItself() {
        DeckEntity deck = deckRepository.save(new DeckEntity("Dinosaur Stomp"));

        // Renaming a deck to its own current name must not count as a collision
        assertFalse(deckRepository.existsByNameIgnoreCaseAndIdNot("Dinosaur Stomp", deck.getId()));
    }

    @Test
    void existsByNameIgnoreCaseAndIdNotFindsAnotherDecksName() {
        DeckEntity deck = deckRepository.save(new DeckEntity("Dinosaur Stomp"));
        deckRepository.save(new DeckEntity("Dragon Hoard"));

        assertTrue(deckRepository.existsByNameIgnoreCaseAndIdNot("Dragon Hoard", deck.getId()));
    }

    @Test
    void findByIdOrThrowReturnsSavedDeck() {
        DeckEntity deck = deckRepository.save(new DeckEntity("Dinosaur Stomp"));

        assertEquals(deck.getId(), deckRepository.findByIdOrThrow(deck.getId()).getId());
    }

    @Test
    void findByIdOrThrowThrowsForUnknownId() {
        assertThrows(DeckNotFoundException.class,
                () -> deckRepository.findByIdOrThrow(UUID.randomUUID()));
    }
}