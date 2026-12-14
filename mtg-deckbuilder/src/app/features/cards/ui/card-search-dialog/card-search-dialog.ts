import { Component, computed, inject, input, output, signal } from '@angular/core';
import { getImage, MtgCard } from '../../models/mtg-card.model';
import { ScryfallService } from '../../data-access/scryfall';
import { DeckStore } from '../../../decks/data-access/deck.store';
import { SearchState } from '../../models/search-state.model';
import { ModalShell } from '../../../../shared/ui/modal-shell/modal-shell';

@Component({
    selector: 'app-card-search-dialog',
    standalone: true,
    templateUrl: './card-search-dialog.html',
    styleUrl: './card-search-dialog.scss',
    host: { '(document:keydown.escape)': 'cancelled.emit()' },
    imports: [ModalShell]
})
export class CardSearchDialog {
    private readonly scryfall = inject(ScryfallService);
    private readonly deckStore = inject(DeckStore);
    protected readonly error = this.deckStore.error;

    readonly title = input.required<string>();
    readonly extraQuery = input('');

    readonly cardPicked = output<MtgCard>();
    readonly cancelled = output<void>();

    protected readonly pageSizeOptions: (number | 'ALL')[] = [5, 10, 15, 'ALL'];
    protected readonly pageSize = signal<number | 'ALL'>('ALL');

    protected readonly columnOptions = [4, 6];
    protected readonly columns = signal(4);

    protected readonly displayedCards = computed(() => {
        const size = this.pageSize();
        const cards = this.state().cards;
        return size === 'ALL' ? cards : cards.slice(0, size);
    });

    protected readonly getImage = getImage;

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
}