import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { DeckStore } from './deck.store';
import { DeckService } from './deck.service';
import { Deck } from '../models/deck.model';
import { DeckFormat } from '../models/deck.format';

function makeDeck(overrides: Partial<Deck> = {}): Deck {
  return {
    id: 'deck-1',
    name: 'Dinosaur Stomp',
    commanderScryfallId: null,
    format: DeckFormat.Commander,
    cards: [],
    createdAt: '2026-12-04T00:00:00Z',
    updatedAt: '2026-12-04T00:00:00Z',
    ...overrides,
  };
}

// A fake error shaped like an HttpErrorResponse whose body is a ProblemDetail.
function problemError(detail: string) {
  return throwError(() => ({ error: { detail } }));
}

describe('DeckStore', () => {
  let store: DeckStore;

  // DeckService replaced by vi.fn() stubs: no HTTP happens in these tests.
  // Each test sets the return value for the methods it exercises.
  const fakeService = {
    getDecks: vi.fn(),
    getDeckById: vi.fn(),
    createDeck: vi.fn(),
    renameDeck: vi.fn(),
    deleteDeck: vi.fn(),
    setCommander: vi.fn(),
    removeCommander: vi.fn(),
    addCardToDeck: vi.fn(),
    updateCardQuantity: vi.fn(),
    removeCardFromDeck: vi.fn(),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    TestBed.configureTestingModule({
      providers: [{ provide: DeckService, useValue: fakeService }],
    });
    store = TestBed.inject(DeckStore);
  });

  it('loadDecks success sets the decks, the count, and clears the error', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck(), makeDeck({ id: 'deck-2' })]));

    store.loadDecks();

    expect(store.decks().map(d => d.id)).toEqual(['deck-1', 'deck-2']);
    expect(store.deckCount()).toBe(2);
    expect(store.error()).toBeNull();
  });

  it('loadDecks failure sets the error from the ProblemDetail detail and leaves decks untouched', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck()]));
    store.loadDecks();

    fakeService.getDecks.mockReturnValue(problemError('Database is down'));
    store.loadDecks();

    expect(store.error()).toBe('Database is down');
    expect(store.decks().map(d => d.id)).toEqual(['deck-1']);
  });

  it('loadDecks failure without a detail falls back to the default message', () => {
    fakeService.getDecks.mockReturnValue(throwError(() => ({})));

    store.loadDecks();

    expect(store.error()).toBe('Error retrieving decks');
  });

  it('getDeckById finds a loaded deck and returns undefined for an unknown id', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck()]));
    store.loadDecks();

    expect(store.getDeckById('deck-1')?.name).toBe('Dinosaur Stomp');
    expect(store.getDeckById('no-such-id')).toBeUndefined();
  });

  it('createDeck success appends the deck and calls onSuccess with it', () => {
    const created = makeDeck();
    fakeService.createDeck.mockReturnValue(of(created));
    const onSuccess = vi.fn();

    store.createDeck('Dinosaur Stomp', DeckFormat.Commander, null, onSuccess);

    expect(store.decks()).toEqual([created]);
    expect(onSuccess).toHaveBeenCalledWith(created);
    expect(store.error()).toBeNull();
  });

  it('createDeck failure leaves the list unchanged and sets the error', () => {
    fakeService.createDeck.mockReturnValue(
      problemError("A deck named 'Dinosaur Stomp' already exists."),
    );

    store.createDeck('Dinosaur Stomp', DeckFormat.Commander, null);

    expect(store.decks()).toEqual([]);
    expect(store.error()).toBe("A deck named 'Dinosaur Stomp' already exists.");
  });

  it('renameDeck with a blank name sets the error and never calls the service', () => {
    store.renameDeck('deck-1', '   ');

    expect(store.error()).toBe('Deck name cannot be empty');
    expect(fakeService.renameDeck).not.toHaveBeenCalled();
  });

  it('renameDeck trims the name, replaces the deck, and calls onSuccess', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck()]));
    store.loadDecks();
    fakeService.renameDeck.mockReturnValue(of(makeDeck({ name: 'Dragon Hoard' })));
    const onSuccess = vi.fn();

    store.renameDeck('deck-1', '  Dragon Hoard  ', onSuccess);

    expect(fakeService.renameDeck).toHaveBeenCalledWith('deck-1', 'Dragon Hoard');
    expect(store.decks()[0].name).toBe('Dragon Hoard');
    expect(onSuccess).toHaveBeenCalled();
  });

  it('deleteDeck success removes the deck from the list', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck(), makeDeck({ id: 'deck-2' })]));
    store.loadDecks();
    fakeService.deleteDeck.mockReturnValue(of(undefined));

    store.deleteDeck('deck-1');

    expect(store.decks().map(d => d.id)).toEqual(['deck-2']);
  });

  it('setCommander success replaces the deck with the updated one', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck()]));
    store.loadDecks();
    fakeService.setCommander.mockReturnValue(of(makeDeck({ commanderScryfallId: 'cmd-1' })));

    store.setCommander('deck-1', 'cmd-1');

    expect(store.decks()[0].commanderScryfallId).toBe('cmd-1');
    expect(store.error()).toBeNull();
  });

  it('setCommander failure without a detail uses the fallback message', () => {
    fakeService.setCommander.mockReturnValue(throwError(() => ({})));

    store.setCommander('deck-1', 'cmd-1');

    expect(store.error()).toBe('Error setting commander');
  });

  it('removeCommander success clears the commander on the stored deck', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck({ commanderScryfallId: 'cmd-1' })]));
    store.loadDecks();
    fakeService.removeCommander.mockReturnValue(of(makeDeck({ commanderScryfallId: null })));

    store.removeCommander('deck-1');

    expect(store.decks()[0].commanderScryfallId).toBeNull();
  });

  it('addCardToDeck success replaces the deck with the response', () => {
    fakeService.getDecks.mockReturnValue(of([makeDeck()]));
    store.loadDecks();
    const updated = makeDeck({
      cards: [{ scryfallId: 'card-1', oracleId: 'oracle-1', quantity: 1 }],
    });
    fakeService.addCardToDeck.mockReturnValue(of(updated));

    store.addCardToDeck('deck-1', { scryfallId: 'card-1', oracleId: 'oracle-1', quantity: 1 });

    expect(fakeService.addCardToDeck).toHaveBeenCalledWith('deck-1', 'card-1', 1);
    expect(store.decks()[0].cards).toHaveLength(1);
  });

  it('clearError resets a set error to null', () => {
    fakeService.getDecks.mockReturnValue(throwError(() => ({})));
    store.loadDecks();
    expect(store.error()).not.toBeNull();

    store.clearError();

    expect(store.error()).toBeNull();
  });
});
