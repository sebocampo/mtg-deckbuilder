package com.cartas.backend.decks.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.cartas.backend.decks.model.DeckFormat;

@Component
public class DeckSizePolicy {
    public void validateDeckSize(DeckFormat format, int deckSize) {
        if (!format.isExactSize()) {
            return;
        }
        if (deckSize > format.mainboardSize()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot have more than " + format.mainboardSize()
                            + " cards in " + format.name() + " format.");
        }
    }
}
