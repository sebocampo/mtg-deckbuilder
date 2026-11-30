package com.cartas.backend.decks.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cartas.backend.decks.controller.dto.AddCardRequest;
import com.cartas.backend.decks.controller.dto.DeckResponse;
import com.cartas.backend.decks.repository.DeckCardRepository;
import com.cartas.backend.decks.repository.DeckRepository;
import com.cartas.backend.entity.DeckCardEntity;
import com.cartas.backend.entity.DeckEntity;
import com.cartas.backend.scryfall.dto.ScryfallLookupResult;
import com.cartas.backend.scryfall.service.ScryfallCardLookupService;

@Service
@Transactional(readOnly = true)
public class DeckCardService {

    private final DeckSizePolicy deckSizePolicy;

    private final DeckRepository deckRepository;

    private final ScryfallCardLookupService scryfallCardLookupService;

    private final DeckCardRepository deckCardRepository;

    private final CopyLimitPolicy copyLimitPolicy;

    public DeckCardService(DeckRepository deckRepository, ScryfallCardLookupService scryfallCardLookupService,
            DeckCardRepository deckCardRepository, CopyLimitPolicy copyLimitPolicy, DeckSizePolicy deckSizePolicy) {
        this.deckRepository = deckRepository;
        this.scryfallCardLookupService = scryfallCardLookupService;
        this.deckCardRepository = deckCardRepository;
        this.copyLimitPolicy = copyLimitPolicy;
        this.deckSizePolicy = deckSizePolicy;
    }

    @Transactional
    public DeckResponse addCard(UUID deckId, AddCardRequest request) {
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);
        deckSizePolicy.validateDeckSize(deck.getFormat(), currentDeckSize(deck) + request.getQuantity());
        ScryfallLookupResult cardInfo = scryfallCardLookupService.lookupCard(request.getScryfallId());

        if (deck.getCommanderScryfallId() != null) {
            isAddCardCommander(deck.getCommanderOracleId(), cardInfo.oracleId());
        }
        Optional<DeckCardEntity> existing = deckCardRepository.findByDeck_IdAndOracleId(deck.getId(),
                cardInfo.oracleId());
        if (existing.isPresent()) {
            DeckCardEntity card = existing.get();
            int resultQuantity = card.getQuantity() + request.getQuantity();
            copyLimitPolicy.validateCopyLimit(deck.getFormat(), cardInfo.isBasicLand(), resultQuantity);
            card.setQuantity(resultQuantity);
        } else {
            copyLimitPolicy.validateCopyLimit(deck.getFormat(), cardInfo.isBasicLand(), request.getQuantity());
            deck.addCard(new DeckCardEntity(
                    request.getScryfallId(), cardInfo.oracleId(), request.getQuantity()));
        }
        return DeckMapper.toResponse(deck);
    }

    @Transactional
    public DeckResponse updateCard(UUID deckId, AddCardRequest request) {
        if (request.getQuantity() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be greater than zero.");
        }
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);
        ScryfallLookupResult cardInfo = scryfallCardLookupService.lookupCard(request.getScryfallId());

        Optional<DeckCardEntity> existing = deckCardRepository.findByDeck_IdAndOracleId(deck.getId(),
                cardInfo.oracleId());
        if (existing.isPresent()) {
            DeckCardEntity card = existing.get();
            int oldQuantity = card.getQuantity();
            copyLimitPolicy.validateCopyLimit(deck.getFormat(), cardInfo.isBasicLand(), request.getQuantity());
            deckSizePolicy.validateDeckSize(deck.getFormat(), currentDeckSize(deck) + (request.getQuantity() - oldQuantity));
            card.setScryfallId(request.getScryfallId());
            card.setQuantity(request.getQuantity());
        } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found in the deck.");
        }
        return DeckMapper.toResponse(deck);
    }

    @Transactional
    public DeckResponse removeCard(UUID deckId, UUID scryfallId) {
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);
        ScryfallLookupResult cardInfo = scryfallCardLookupService.lookupCard(scryfallId);

        Optional<DeckCardEntity> existing = deckCardRepository.findByDeck_IdAndOracleId(deck.getId(),
                cardInfo.oracleId());
        if (existing.isPresent()) {
            DeckCardEntity card = existing.get();
            deck.removeCard(card);
        } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Card not found in the deck.");
        }
        return DeckMapper.toResponse(deck);
    }

// Private Methods

    private static void isAddCardCommander(UUID currentCommanderOracleId, UUID oracleId) {
        if (currentCommanderOracleId.equals(oracleId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Card is already set as the commander of this deck.");
        }
    }

    private int currentDeckSize(DeckEntity deck) {
        List<DeckCardEntity> cards = deck.getCards();
        int result = 0;
        for (DeckCardEntity card : cards) {
            result += card.getQuantity();
        }
        return deck.getFormat().isExactSize() ? result + 1 : result;
    }
}
