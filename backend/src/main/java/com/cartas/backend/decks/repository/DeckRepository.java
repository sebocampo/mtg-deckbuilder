package com.cartas.backend.decks.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cartas.backend.decks.exception.DeckNotFoundException;
import com.cartas.backend.entity.DeckEntity;

import java.util.UUID;

public interface DeckRepository
                extends JpaRepository<DeckEntity, UUID> {

        boolean existsByNameIgnoreCase(String name);

        boolean existsByNameIgnoreCaseAndIdNot(String name, UUID deckId);

        default DeckEntity findByIdOrThrow(UUID deckId) {
                return findById(deckId)
                                .orElseThrow(() -> new DeckNotFoundException(deckId));
        }
}