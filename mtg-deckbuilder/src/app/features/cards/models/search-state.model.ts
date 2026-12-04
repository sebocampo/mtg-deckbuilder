import { MtgCard } from "./mtg-card.model";

export interface SearchState {
    status: 'idle' | 'loading' | 'success' | 'error';
    cards: MtgCard[];
    message?: string;
}

export interface SearchResult {
    noCardFound: 'No matching cards found.';
    unableToSearch: 'Unable to search cards. Please try again.';
}