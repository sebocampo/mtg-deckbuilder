package com.cartas.backend.decks.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.hibernate.exception.ConstraintViolationException;

import com.cartas.backend.entity.DeckCardEntity;
import com.cartas.backend.entity.DeckEntity;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class DeckCardRepositoryTest {

    @Autowired
    private DeckRepository deckRepository;

    @Autowired
    private DeckCardRepository deckCardRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void findByDeckIdAndOracleIdFindsSavedCard() {
        UUID scryfallId = UUID.randomUUID();
        UUID oracleId = UUID.randomUUID();
        DeckEntity deck = new DeckEntity("Dinosaur Stomp");
        deck.addCard(new DeckCardEntity(scryfallId, oracleId, 2));
        deckRepository.save(deck);

        assertTrue(deckCardRepository.findByDeck_IdAndOracleId(deck.getId(), oracleId).isPresent());
        assertEquals(2, deckCardRepository
                .findByDeck_IdAndOracleId(deck.getId(), oracleId).orElseThrow().getQuantity());
    }

    @Test
    void findByDeckIdAndOracleIdReturnsEmptyForUnknownOracleId() {
        DeckEntity deck = new DeckEntity("Dinosaur Stomp");
        deck.addCard(new DeckCardEntity(UUID.randomUUID(), UUID.randomUUID(), 1));
        deckRepository.save(deck);

        assertFalse(deckCardRepository
                .findByDeck_IdAndOracleId(deck.getId(), UUID.randomUUID()).isPresent());
    }

    @Test
    void findByDeckIdAndOracleIdIsScopedToItsOwnDeck() {
        UUID oracleId = UUID.randomUUID();
        DeckEntity deckA = new DeckEntity("Dinosaur Stomp");
        deckA.addCard(new DeckCardEntity(UUID.randomUUID(), oracleId, 1));
        deckRepository.save(deckA);
        DeckEntity deckB = deckRepository.save(new DeckEntity("Dragon Hoard"));

        // Same oracle id, different deck: the lookup must not cross decks.
        assertFalse(deckCardRepository
                .findByDeck_IdAndOracleId(deckB.getId(), oracleId).isPresent());
    }

    @Test
    void duplicateOracleIdInSameDeckViolatesUniqueConstraintOnFlush() {
        UUID oracleId = UUID.randomUUID();
        DeckEntity deck = new DeckEntity("Dinosaur Stomp");
        deck.addCard(new DeckCardEntity(UUID.randomUUID(), oracleId, 1));
        deck.addCard(new DeckCardEntity(UUID.randomUUID(), oracleId, 1));
        deckRepository.save(deck);

        // Constraints fire on flush, not on save: Hibernate holds the duplicate
        // in memory until the flush sends it to Postgres.
        ConstraintViolationException ex = assertThrows(ConstraintViolationException.class,
                () -> entityManager.flush());
        assertEquals("uq_deck_cards_deck_oracle", ex.getConstraintName());
    }
}