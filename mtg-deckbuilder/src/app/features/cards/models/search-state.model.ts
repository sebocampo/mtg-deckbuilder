import { MtgCard } from "./mtg-card.model";

export interface SearchState {
    status: 'idle' | 'loading' | 'success' | 'error';
    cards: MtgCard[];
    message?: string;
}