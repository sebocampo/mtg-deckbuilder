import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { CardSearch } from './card-search';

describe('CardSearch', () => {
  let component: CardSearch;
  let fixture: ComponentFixture<CardSearch>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CardSearch],
      providers: [
        // CardSearch injects ActivatedRoute and Router directly, and its
        // services (DeckStore, ScryfallService) sit on HttpClient.
        // An empty route table gives it a param-less ActivatedRoute,
        // which puts the page in general search mode (no deck id).
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(CardSearch);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
