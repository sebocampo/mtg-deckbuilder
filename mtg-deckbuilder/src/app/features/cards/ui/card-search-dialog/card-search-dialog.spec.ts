import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CardSearchDialog } from './card-search-dialog';
import { ScryfallService } from '../../data-access/scryfall';
import { DeckStore } from '../../../decks/data-access/deck.store';
import { MtgCard } from '../../models/mtg-card.model';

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

function searchResponse(cards: MtgCard[]) {
  return { object: 'list', total_cards: cards.length, has_more: false, data: cards };
}

describe('CardSearchDialog', () => {
  let component: CardSearchDialog;
  let fixture: ComponentFixture<CardSearchDialog>;

  // The dialog only reads deckStore.error; Scryfall is stubbed per test.
  const fakeScryfall = { searchCards: vi.fn() };
  const fakeStore = { error: signal<string | null>(null) };

  // state is protected by design; tests read it through a loose view.
  const state = () => (component as unknown as { state: () => unknown }).state() as {
    status: string;
    cards: MtgCard[];
    message?: string;
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [CardSearchDialog],
      providers: [
        { provide: ScryfallService, useValue: fakeScryfall },
        { provide: DeckStore, useValue: fakeStore },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CardSearchDialog);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('title', 'Choose a commander');
    fixture.detectChanges();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('renders the title passed in', () => {
    const heading = fixture.nativeElement.querySelector('h2') as HTMLElement;
    expect(heading.textContent).toContain('Choose a commander');
  });

  it('typing fewer than 2 characters stays idle and never searches', () => {
    vi.useFakeTimers();

    component.onSearchText('s');
    vi.advanceTimersByTime(1000);

    expect(fakeScryfall.searchCards).not.toHaveBeenCalled();
    expect(state().status).toBe('idle');
  });

  it('searches only after the 350ms debounce, with the typed text', () => {
    vi.useFakeTimers();
    fakeScryfall.searchCards.mockReturnValue(of(searchResponse([makeCard()])));

    component.onSearchText('pan');
    vi.advanceTimersByTime(349);
    expect(fakeScryfall.searchCards).not.toHaveBeenCalled();

    vi.advanceTimersByTime(1);
    expect(fakeScryfall.searchCards).toHaveBeenCalledWith('pan');
    expect(state().status).toBe('success');
    expect(state().cards).toHaveLength(1);
  });

  it('typing again restarts the debounce window', () => {
    vi.useFakeTimers();
    fakeScryfall.searchCards.mockReturnValue(of(searchResponse([])));

    component.onSearchText('pa');
    vi.advanceTimersByTime(200);
    component.onSearchText('pan');
    vi.advanceTimersByTime(200);
    expect(fakeScryfall.searchCards).not.toHaveBeenCalled();

    vi.advanceTimersByTime(150);
    expect(fakeScryfall.searchCards).toHaveBeenCalledTimes(1);
    expect(fakeScryfall.searchCards).toHaveBeenCalledWith('pan');
  });

  it('appends the extraQuery to the search text', () => {
    vi.useFakeTimers();
    fixture.componentRef.setInput(
      'extraQuery',
      '((t:legendary t:creature) or o:"can be your commander")',
    );
    fakeScryfall.searchCards.mockReturnValue(of(searchResponse([makeCard()])));

    component.onSearchText('pantlaza');
    vi.advanceTimersByTime(350);

    expect(fakeScryfall.searchCards).toHaveBeenCalledWith(
      'pantlaza ((t:legendary t:creature) or o:"can be your commander")',
    );
  });

  it('a Scryfall 404 becomes a success state with the no-matches message', () => {
    vi.useFakeTimers();
    fakeScryfall.searchCards.mockReturnValue(throwError(() => ({ status: 404 })));

    component.onSearchText('zzzz');
    vi.advanceTimersByTime(350);

    expect(state().status).toBe('success');
    expect(state().cards).toEqual([]);
    expect(state().message).toBe('No matching cards found.');
  });

  it('any other error becomes the error state with the try-again message', () => {
    vi.useFakeTimers();
    fakeScryfall.searchCards.mockReturnValue(throwError(() => ({ status: 500 })));

    component.onSearchText('pantlaza');
    vi.advanceTimersByTime(350);

    expect(state().status).toBe('error');
    expect(state().message).toBe('Unable to search cards. Please try again.');
  });

  it('clicking a result emits cardPicked with that card', () => {
    vi.useFakeTimers();
    const card = makeCard();
    fakeScryfall.searchCards.mockReturnValue(of(searchResponse([card])));
    const picked: MtgCard[] = [];
    component.cardPicked.subscribe(c => picked.push(c));

    component.onSearchText('pantlaza');
    vi.advanceTimersByTime(350);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      'button.card-result',
    ) as HTMLButtonElement;
    expect(button).toBeTruthy();
    button.click();

    expect(picked).toEqual([card]);
  });

  it('pressing Escape emits cancelled', () => {
    let cancelled = false;
    component.cancelled.subscribe(() => (cancelled = true));

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));

    expect(cancelled).toBe(true);
  });

  it('clicking the close button emits cancelled', () => {
    let cancelled = false;
    component.cancelled.subscribe(() => (cancelled = true));

    const button = fixture.nativeElement.querySelector(
      'button.close-button',
    ) as HTMLButtonElement;
    button.click();

    expect(cancelled).toBe(true);
  });
});
