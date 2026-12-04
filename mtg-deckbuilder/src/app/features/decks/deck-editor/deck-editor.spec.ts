import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideRouter, Router } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { DeckEditor } from './deck-editor';
import { DeckStore } from '../data-access/deck.store';
import { CardCacheService } from '../../cards/data-access/card-cache';
import { Deck } from '../models/deck.model';
import { DeckFormat } from '../models/deck.format';
import { MtgCard } from '../../cards/models/mtg-card.model';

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

function makeCard(overrides: Partial<MtgCard> = {}): MtgCard {
  return {
    id: '150a35f8-bbdc-4f6e-98e3-3bd6a3b8154a',
    oracle_id: 'b828ba28-e98d-498b-9ab4-d4aa7143e407',
    name: 'Pantlaza, Sun-Favored',
    set_name: 'The Lost Caverns of Ixalan Commander',
    set: 'lcc',
    collector_number: '4',
    released_at: '2023-11-17',
    cmc: 5,
    type_line: 'Legendary Creature — Dinosaur',
    color_identity: ['G', 'R', 'W'],
    ...overrides,
  };
}

describe('DeckEditor', () => {
  let component: DeckEditor;
  let fixture: ComponentFixture<DeckEditor>;
  let navigateSpy: ReturnType<typeof vi.spyOn>;

  const deck = makeDeck();

  // The editor's collaborators, replaced with recording fakes.
  // getDeckById is a plain function on the real store; the fake mirrors that.
  const fakeStore = {
    error: signal<string | null>(null),
    clearError: vi.fn(),
    getDeckById: vi.fn((_id: string) => deck as Deck | undefined),
    deleteDeck: vi.fn(),
    removeCommander: vi.fn(),
    setCommander: vi.fn(),
    renameDeck: vi.fn(),
    removeCard: vi.fn(),
  };
  const fakeCardCache = { getCard: vi.fn(() => of(makeCard())) };

  // The editor's template fields are protected; tests use a loose view.
  const view = () =>
    component as unknown as {
      addCommander: () => boolean;
      editing: () => boolean;
      deckToDelete: { set: (d: Deck | null) => void; (): Deck | null };
      removeCommanderFromDeck: { set: (d: Deck | null) => void; (): Deck | null };
      isCommanderDeck: () => boolean;
    };

  beforeEach(async () => {
    vi.clearAllMocks();
    fakeStore.getDeckById.mockImplementation((_id: string) => deck as Deck | undefined);
    await TestBed.configureTestingModule({
      imports: [DeckEditor],
      providers: [
        // Real router providers with an empty route table: the template's
        // RouterLink injects ActivatedRoute, which a bare Router fake
        // does not provide (NG0201). Navigation itself is spied on below.
        provideRouter([]),
        { provide: DeckStore, useValue: fakeStore },
        { provide: CardCacheService, useValue: fakeCardCache },
      ],
    }).compileComponents();

    navigateSpy = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    fixture = TestBed.createComponent(DeckEditor);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('id', 'deck-1');
    fixture.detectChanges();
  });

  it('clears the store error on init', () => {
    expect(fakeStore.clearError).toHaveBeenCalled();
  });

  it('isCommanderDeck is true for a Commander deck', () => {
    expect(view().isCommanderDeck()).toBe(true);
  });

  it('isCommanderDeck is false for a Standard deck', () => {
    fakeStore.getDeckById.mockImplementation(
      (_id: string) => makeDeck({ format: DeckFormat.Standard }) as Deck | undefined,
    );
    const second = TestBed.createComponent(DeckEditor);
    second.componentRef.setInput('id', 'deck-1');
    const secondView = second.componentInstance as unknown as {
      isCommanderDeck: () => boolean;
    };
    expect(secondView.isCommanderDeck()).toBe(false);
  });

  it('addCommanderPopup opens the popup and clears the error', () => {
    component.addCommanderPopup(true);

    expect(view().addCommander()).toBe(true);
    expect(fakeStore.clearError).toHaveBeenCalled();
  });

  it('onCommanderChosen asks the store to set the commander for this deck', () => {
    const card = makeCard();

    component.onCommanderChosen(card);

    expect(fakeStore.setCommander).toHaveBeenCalledWith(
      'deck-1',
      card.id,
      expect.any(Function),
    );
  });

  it('the popup stays open until the store success callback runs, then closes', () => {
    component.addCommanderPopup(true);
    component.onCommanderChosen(makeCard());

    // No callback yet: this is the "request still in flight / failed" state.
    expect(view().addCommander()).toBe(true);

    const onSuccess = fakeStore.setCommander.mock.calls[0][2] as () => void;
    onSuccess();

    expect(view().addCommander()).toBe(false);
  });

  it('confirmRemoveCommander delegates to the store and clears the prompt on success', () => {
    view().removeCommanderFromDeck.set(deck);

    component.confirmRemoveCommander();

    expect(fakeStore.removeCommander).toHaveBeenCalledWith(
      'deck-1',
      expect.any(Function),
    );
    const onSuccess = fakeStore.removeCommander.mock.calls[0][1] as () => void;
    onSuccess();
    expect(view().removeCommanderFromDeck()).toBeNull();
  });

  it('confirmRemoveCommander with no deck staged does nothing', () => {
    component.confirmRemoveCommander();

    expect(fakeStore.removeCommander).not.toHaveBeenCalled();
  });

  it('confirmDelete deletes through the store and navigates to the library on success', () => {
    view().deckToDelete.set(deck);

    component.confirmDelete();

    expect(fakeStore.deleteDeck).toHaveBeenCalledWith('deck-1', expect.any(Function));
    const onSuccess = fakeStore.deleteDeck.mock.calls[0][1] as () => void;
    onSuccess();
    expect(navigateSpy).toHaveBeenCalledWith(['/decks']);
    expect(view().deckToDelete()).toBeNull();
  });

  it('renameDeck delegates to the store and exits editing on success', () => {
    (view().editing as unknown as { set: (v: boolean) => void }).set(true);

    component.renameDeck('Dragon Hoard');

    expect(fakeStore.renameDeck).toHaveBeenCalledWith(
      'deck-1',
      'Dragon Hoard',
      expect.any(Function),
    );
    const onSuccess = fakeStore.renameDeck.mock.calls[0][2] as () => void;
    onSuccess();
    expect(view().editing()).toBe(false);
  });

  it('removeCard delegates to the store with the route id', () => {
    component.removeCard('card-1');

    expect(fakeStore.removeCard).toHaveBeenCalledWith('deck-1', 'card-1');
  });
});
