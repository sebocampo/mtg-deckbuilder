import { Component, inject, input, output, signal } from '@angular/core';
import { ReactiveFormsModule } from '@angular/forms';
import { MtgCard } from '../../models/mtg-card.model';
import { ScryfallService } from '../../data-access/scryfall';
import { DeckStore } from '../../../decks/data-access/deck.store';

interface SearchState {
    status: 'idle' | 'loading' | 'success' | 'error';
    cards: MtgCard[];
    message?: string;
}

@Component({
    selector: 'app-card-search-dialog',
    standalone: true,
    imports: [ReactiveFormsModule],
    templateUrl: './card-search-dialog.html',
    styleUrl: './card-search-dialog.scss',
    host: { '(document:keydown.escape)': 'cancelled.emit()' }
})
export class CardSearchDialog {
    private readonly scryfall = inject(ScryfallService);
    private readonly deckStore = inject(DeckStore);
    protected readonly error = this.deckStore.error;

    readonly title = input.required<string>();
    readonly extraQuery = input('');

    readonly cardPicked = output<MtgCard>();
    readonly cancelled = output<void>();

    protected readonly state = signal<SearchState>({ status: 'idle', cards: [] });

    private debounceTimer = 0;

    onSearchText(raw: string): void {
        window.clearTimeout(this.debounceTimer);

        const query = raw.trim();
        if (query.length < 2) {
            this.state.set({ status: 'idle', cards: [] });
            return;
        }

        this.debounceTimer = window.setTimeout(() => this.runSearch(query), 350);
    }

    private runSearch(query: string): void {
        this.state.set({ status: 'loading', cards: [] });

        const fullQuery = [query, this.extraQuery()]
            .filter(part => part.length > 0)
            .join(' ');

        this.scryfall.searchCards(fullQuery).subscribe({
            next: response => this.state.set({ status: 'success', cards: response.data }),
            error: err => this.state.set(err.status === 404
                ? { status: 'success', cards: [], message: 'No matching cards found.' }
                : { status: 'error', cards: [], message: 'Unable to search cards. Please try again.' })
        });
    }

    getImage(card: MtgCard): string {
        return card.image_uris?.normal
            ?? card.card_faces?.find(face => face.image_uris)?.image_uris?.normal
            ?? '';
    }
}