import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DeckStore } from '../data-access/deck.store';
import { Deck, deckCardCount } from '../models/deck.model';
import { CardCacheService } from '../../cards/data-access/card-cache';
import { MtgCard } from '../../cards/models/mtg-card.model';
import { AsyncPipe, TitleCasePipe } from '@angular/common';
import { Observable } from 'rxjs';
import { DeckFormat } from '../models/deck.format';

const MANA_VARS: Record<string, string> = {
  W: 'var(--mana-w)', U: 'var(--mana-u)', B: 'var(--mana-b)',
  R: 'var(--mana-r)', G: 'var(--mana-g)',
};

@Component({
  selector: 'app-deck-library',
  standalone: true,
  imports: [RouterLink, AsyncPipe, TitleCasePipe],
  templateUrl: './deck-library.html',
  styleUrl: './deck-library.scss',
})

export class DeckLibrary {
  private readonly deckStore = inject(DeckStore);
  protected readonly decks = this.deckStore.decks;
  protected readonly error = this.deckStore.error;
  protected readonly deckCardCount = deckCardCount;
  protected readonly searchQuery = signal('');

  protected readonly pageSizeOptions: (number | 'ALL')[] = [5, 10, 15, 'ALL'];
  protected readonly pageSize = signal<number | 'ALL'>('ALL');

  protected readonly columnOptions = [4, 6];
  protected readonly columns = signal(4);

  protected readonly displayedDecks = computed(() => {
    const size = this.pageSize();
    const decks = this.filteredDecks();
    return size === 'ALL' ? decks : decks.slice(0, size);
  });

  protected readonly formatQuery = signal<DeckFormat | 'ALL'>('ALL');
  protected readonly deckFormats: (DeckFormat | 'ALL')[] = ['ALL', ...Object.values(DeckFormat)];

  private readonly cardCache = inject(CardCacheService);

  ngOnInit() {
    this.deckStore.clearError();
    this.deckStore.loadDecks();
  }

  protected readonly filteredDecks = computed(() => {
    const query = this.searchQuery().trim().toLowerCase();
    const format = this.formatQuery();

    return this.decks().filter(deck =>
      (format === 'ALL' || deck.format === format) &&
      (!query || deck.name.toLowerCase().includes(query)));
  });

  protected commanderCard(scryfallId: string) {
    return this.cardCache.getCard(scryfallId);
  }

  protected showFirstCardImage(deck: Deck): Observable<MtgCard> | null {
    if (deck.cards.length > 0) {
      const firstCard = deck.cards[0];
      return this.cardCache.getCard(firstCard.scryfallId);
    }
    return null;
  }

  protected manaVar(color: string): string {
    return MANA_VARS[color] ?? 'transparent';
  }

  protected glow(colors: string[]): string {
    if (!colors.length) return 'none';
    return colors
      .map(c => `0 0 16px -2px ${MANA_VARS[c] ?? 'transparent'}`)
      .join(', ');
  }

  protected artCrop(card: MtgCard): string {
    return card.image_uris?.art_crop
      ?? card.card_faces?.[0]?.image_uris?.art_crop ?? '';
  }
}
