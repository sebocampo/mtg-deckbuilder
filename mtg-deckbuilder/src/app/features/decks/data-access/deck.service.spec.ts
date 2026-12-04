import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { DeckService } from './deck.service';
import { Deck } from '../models/deck.model';
import { DeckFormat } from '../models/deck.format';

// The backend base URL, exactly as hardcoded in DeckService.
const BASE = 'http://localhost:8081/api/decks';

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

describe('DeckService', () => {
  let service: DeckService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DeckService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    // Fails the test if any request was fired but never matched/flushed.
    httpMock.verify();
  });

  it('getDecks sends GET to the base URL and returns the list', () => {
    let result: Deck[] | undefined;
    service.getDecks().subscribe(decks => (result = decks));

    const req = httpMock.expectOne(BASE);
    expect(req.request.method).toBe('GET');
    req.flush([makeDeck()]);

    expect(result).toEqual([makeDeck()]);
  });

  it('getDeckById sends GET to the deck URL', () => {
    let result: Deck | undefined;
    service.getDeckById('deck-1').subscribe(deck => (result = deck));

    const req = httpMock.expectOne(`${BASE}/deck-1`);
    expect(req.request.method).toBe('GET');
    req.flush(makeDeck());

    expect(result).toEqual(makeDeck());
  });

  it('createDeck without a commander sends POST with no commanderScryfallId in the body', () => {
    service.createDeck('Dinosaur Stomp', DeckFormat.Commander, null).subscribe();

    const req = httpMock.expectOne(BASE);
    expect(req.request.method).toBe('POST');
    // toEqual is exact: a commanderScryfallId key in the body would fail this.
    expect(req.request.body).toEqual({ name: 'Dinosaur Stomp', format: 'COMMANDER' });
    req.flush(makeDeck());
  });

  it('createDeck with a commander includes commanderScryfallId in the body', () => {
    service.createDeck('Dinosaur Stomp', DeckFormat.Commander, 'cmd-1').subscribe();

    const req = httpMock.expectOne(BASE);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      name: 'Dinosaur Stomp',
      format: 'COMMANDER',
      commanderScryfallId: 'cmd-1',
    });
    req.flush(makeDeck({ commanderScryfallId: 'cmd-1' }));
  });

  it('createDeck surfaces the backend ProblemDetail on error', () => {
    let error: { status: number; error: { detail: string } } | undefined;
    service
      .createDeck('Dinosaur Stomp', DeckFormat.Commander, null)
      .subscribe({ error: err => (error = err) });

    const req = httpMock.expectOne(BASE);
    req.flush(
      { detail: "A deck named 'Dinosaur Stomp' already exists." },
      { status: 400, statusText: 'Bad Request' },
    );

    expect(error?.status).toBe(400);
    expect(error?.error.detail).toBe("A deck named 'Dinosaur Stomp' already exists.");
  });

  it('renameDeck sends PATCH with the new name', () => {
    service.renameDeck('deck-1', 'Dragon Hoard').subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ name: 'Dragon Hoard' });
    req.flush(makeDeck({ name: 'Dragon Hoard' }));
  });

  it('deleteDeck sends DELETE to the deck URL', () => {
    service.deleteDeck('deck-1').subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(null);
  });

  it('setCommander sends PUT to the commander URL with the scryfall id', () => {
    service.setCommander('deck-1', 'cmd-1').subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1/commander`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body).toEqual({ commanderScryfallId: 'cmd-1' });
    req.flush(makeDeck({ commanderScryfallId: 'cmd-1' }));
  });

  it('removeCommander sends DELETE to the commander URL', () => {
    service.removeCommander('deck-1').subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1/commander`);
    expect(req.request.method).toBe('DELETE');
    req.flush(makeDeck());
  });

  it('addCardToDeck sends POST to the cards URL with scryfall id and quantity', () => {
    service.addCardToDeck('deck-1', 'card-1', 2).subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1/cards`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ scryfallId: 'card-1', quantity: 2 });
    req.flush(makeDeck());
  });

  it('updateCardQuantity sends PATCH to the cards URL with the id in the body', () => {
    service.updateCardQuantity('deck-1', 'card-1', 3).subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1/cards`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ scryfallId: 'card-1', quantity: 3 });
    req.flush(makeDeck());
  });

  it('removeCardFromDeck sends DELETE with the scryfall id in the URL', () => {
    service.removeCardFromDeck('deck-1', 'card-1').subscribe();

    const req = httpMock.expectOne(`${BASE}/deck-1/cards/card-1`);
    expect(req.request.method).toBe('DELETE');
    req.flush(makeDeck());
  });
});
