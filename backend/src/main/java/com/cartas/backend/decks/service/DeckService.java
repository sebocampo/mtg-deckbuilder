package com.cartas.backend.decks.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.cartas.backend.decks.controller.dto.DeckResponse;
import com.cartas.backend.decks.model.DeckFormat;
import com.cartas.backend.decks.repository.DeckCardRepository;
import com.cartas.backend.decks.repository.DeckRepository;
import com.cartas.backend.entity.DeckCardEntity;
import com.cartas.backend.entity.DeckEntity;
import com.cartas.backend.scryfall.dto.ScryfallLookupResult;
import com.cartas.backend.scryfall.service.ScryfallCardLookupService;

@Service
@Transactional(readOnly = true)
public class DeckService {
    private final DeckRepository deckRepository;

    private final DeckCardRepository deckCardRepository;

    private final ScryfallCardLookupService scryfallCardLookupService;

    public DeckService(DeckRepository deckRepository, ScryfallCardLookupService scryfallCardLookupService,
            DeckCardRepository deckCardRepository) {
        this.deckRepository = deckRepository;
        this.scryfallCardLookupService = scryfallCardLookupService;
        this.deckCardRepository = deckCardRepository;
    }

    // Deck Transactions

    @Transactional
    public DeckResponse createDeck(String name, UUID commanderScryfallId, DeckFormat format) {
        String trimmedName = name.trim();
        if (deckRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A deck named '" + trimmedName + "' already exists.");
        }

        DeckEntity deck = new DeckEntity(trimmedName);
        deck.setCommanderScryfallId(commanderScryfallId);
        if (commanderScryfallId != null) {
            ScryfallLookupResult cardInfo = scryfallCardLookupService.lookupCard(commanderScryfallId);
            isCardValidForCommanderSpot(cardInfo);
            deck.setCommanderOracleId(cardInfo.oracleId());
        }
        deck.setFormat(format);
        return DeckMapper.toResponse(deckRepository.save(deck));
    }

    public List<DeckResponse> getAllDecks() {
        return deckRepository.findAll().stream()
                .map(DeckMapper::toResponse)
                .toList();
    }

    public DeckResponse getDeck(UUID deckId) {
        return DeckMapper.toResponse(deckRepository.findByIdOrThrow(deckId));
    }

    @Transactional
    public DeckResponse renameDeck(UUID deckId, String newName) {
        String trimmedName = newName.trim();
        if (deckRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, deckId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A deck named '" + trimmedName + "' already exists.");
        }
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);
        deck.setName(trimmedName);
        return DeckMapper.toResponse(deck);
    }

    @Transactional
    public void deleteDeck(UUID deckId) {
        deckRepository.delete(deckRepository.findByIdOrThrow(deckId));
    }

    @Transactional
    public DeckResponse setCommander(UUID deckId, UUID commanderScryfallId) {
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);
        ScryfallLookupResult cardInfo = scryfallCardLookupService.lookupCard(commanderScryfallId);

        Optional<DeckCardEntity> existing = deckCardRepository.findByDeck_IdAndOracleId(deck.getId(),
                cardInfo.oracleId());
        if (existing.isPresent()) {
            // Possibly have logic to eventually move card from in the deck to the commander
            // slot, but for now just throw an error.
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Commander cannot be a card already in the deck.");
        }

       isCardValidForCommanderSpot(cardInfo);

        deck.setCommanderScryfallId(commanderScryfallId);
        deck.setCommanderOracleId(cardInfo.oracleId());
        return DeckMapper.toResponse(deck);
    }

    @Transactional
    public DeckResponse removeCommander(UUID deckId) {
        DeckEntity deck = deckRepository.findByIdOrThrow(deckId);

        if (deck.getCommanderScryfallId() != null) {
            deck.setCommanderScryfallId(null);
            deck.setCommanderOracleId(null);
        }

        return DeckMapper.toResponse(deck);
    }

    // Private Methods

    protected static void isCardValidForCommanderSpot(ScryfallLookupResult cardInfo) {
        if (!cardInfo.isCommanderEligible()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Commander must be a legendary creature or the oracle text mentions this can be a commander.");
        }
    }
}
