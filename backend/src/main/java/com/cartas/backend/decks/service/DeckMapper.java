package com.cartas.backend.decks.service;

import java.util.List;

import com.cartas.backend.decks.controller.dto.DeckCardResponse;
import com.cartas.backend.decks.controller.dto.DeckResponse;
import com.cartas.backend.entity.DeckCardEntity;
import com.cartas.backend.entity.DeckEntity;

public final class DeckMapper {

    private DeckMapper() {};

    public static DeckResponse toResponse(DeckEntity deck) {
        List<DeckCardResponse> cards = deck.getCards().stream()
                .map(DeckMapper::toCardResponse)
                .toList();
        return new DeckResponse(
                deck.getId(),
                deck.getName(),
                deck.getFormat(),
                deck.getCommanderScryfallId(),
                deck.getCreatedAt(),
                deck.getUpdatedAt(),
                cards);
    }

    public static DeckCardResponse toCardResponse(DeckCardEntity card) {
        return new DeckCardResponse(
                card.getScryfallId(),
                card.getOracleId(),
                card.getQuantity(),
                card.getCreatedAt(),
                card.getUpdatedAt());
    }
}
