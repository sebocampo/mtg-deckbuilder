
import { Component, computed, inject, signal } from '@angular/core';
import { AsyncPipe } from '@angular/common';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  map,
  of,
  startWith,
  switchMap
} from 'rxjs';

import { ActivatedRoute, Router } from '@angular/router';
import { DeckStore } from '../../decks/data-access/deck.store';
import { ScryfallService } from '../data-access/scryfall';
import { getImage, MtgCard } from '../models/mtg-card.model';
import { SearchState } from '../models/search-state.model';
import { ModalShell } from '../../../shared/ui/modal-shell/modal-shell';

@Component({
  selector: 'app-card-search',
  standalone: true,
  imports: [ReactiveFormsModule, AsyncPipe, ModalShell],
  templateUrl: './card-search.html',
  styleUrl: './card-search.scss'
})
export class CardSearch {
  private readonly scryfall = inject(ScryfallService);

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly deckStore = inject(DeckStore);

  protected readonly error = this.deckStore.error;

  // Null means we're in the general /search page.
  protected readonly deckId = this.route.snapshot.paramMap.get('id');

  // True when the user is adding cards to a deck.
  protected readonly isDeckMode = this.deckId !== null;

  protected readonly currentDeck = this.deckId
    ? this.deckStore.getDeckById(this.deckId)
    : undefined;

  protected readonly addedMessage = signal('');

  protected readonly searchControl = new FormControl('', {
    nonNullable: true
  });

  protected readonly pageSizeOptions: (number | 'ALL')[] = [5, 10, 15, 'ALL'];
  protected readonly pageSize = signal<number | 'ALL'>('ALL');

  protected readonly columnOptions = [4, 6];
  protected readonly columns = signal(4);

  protected visibleCards(cards: MtgCard[]): MtgCard[] {
    const size = this.pageSize();
    return size === 'ALL' ? cards : cards.slice(0, size);
  }

  protected readonly getImage = getImage;

  protected readonly selectedCard = signal<MtgCard | null>(null);

  protected readonly results$ = this.searchControl.valueChanges.pipe(
    startWith(this.searchControl.value),
    map(value => value.trim()),
    debounceTime(350),
    distinctUntilChanged(),
    switchMap(query => {
      if (query.length < 2) {
        return of<SearchState>({
          status: 'idle',
          cards: []
        });
      }

      return this.scryfall.searchCards(query).pipe(
        map(response => ({
          status: 'success' as const,
          cards: response.data
        })),
        startWith<SearchState>({
          status: 'loading',
          cards: []
        }),
        catchError(error => {
          return of<SearchState>({
            status: error.status === 404 ? 'success' : 'error',
            cards: [],
            message: error.status === 404
              ? 'No matching cards found.'
              : 'Unable to search cards. Please try again.'
          });
        })
      );
    })
  );

  openPreview(card: MtgCard): void {
    this.addedMessage.set('');
    this.selectedCard.set(card);
    this.deckStore.clearError();
  }

  closePreview(): void {
    this.selectedCard.set(null);
    this.addedMessage.set('');
  }

  addCardToDeck(card: MtgCard): void {
    const deckId = this.deckId;

    if (!deckId || !this.deckStore.getDeckById(deckId)) {
      return;
    }
    this.deckStore.addCardToDeck(deckId, {
      scryfallId: card.id,
      oracleId: card.oracle_id,
      quantity: 1
    }, () => {
      // Close the preview.
      this.selectedCard.set(null);

      // Keep the search results visible.
      this.addedMessage.set(`${card.name} added to deck!`);
    });

  }

  backToDeck(): void {
    if (!this.deckId) return;

    void this.router.navigate(['/decks', this.deckId]);
  }


}
