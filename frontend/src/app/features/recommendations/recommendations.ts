import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { RecommendationService } from '../../core/services/recommendation-service';
import {
  PersonalizedRecommendation,
  TravelHistoryEntry,
} from '../../shared/models/recommendation';

type RecommendationsTab = 'recommended' | 'history';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink],
  selector: 'app-recommendations',
  styleUrl: './recommendations.css',
  templateUrl: './recommendations.html',
})
export class Recommendations implements OnInit {
  private readonly recommendationService = inject(RecommendationService);

  readonly activeTab = signal<RecommendationsTab>('recommended');
  readonly recommendations = signal<PersonalizedRecommendation[]>([]);
  readonly history = signal<TravelHistoryEntry[]>([]);
  readonly recommendationsLoading = signal(true);
  readonly historyLoading = signal(false);
  readonly recommendationsError = signal('');
  readonly historyError = signal('');
  readonly historyLoaded = signal(false);
  readonly ratingStars = [1, 2, 3, 4, 5];

  ngOnInit(): void {
    this.loadRecommendations();
  }

  showTab(tab: RecommendationsTab): void {
    this.activeTab.set(tab);
    if (tab === 'history' && !this.historyLoaded() && !this.historyLoading()) {
      this.loadHistory();
    }
  }

  refreshCurrentTab(): void {
    if (this.activeTab() === 'recommended') {
      this.loadRecommendations();
    } else {
      this.loadHistory();
    }
  }

  loadRecommendations(): void {
    this.recommendationsLoading.set(true);
    this.recommendationsError.set('');

    this.recommendationService.getRecommendations(10).subscribe({
      next: (items) => {
        this.recommendations.set(items);
        this.recommendationsLoading.set(false);
      },
      error: () => {
        this.recommendations.set([]);
        this.recommendationsError.set(
          'We could not load your recommendations. Please try again.',
        );
        this.recommendationsLoading.set(false);
      },
    });
  }

  loadHistory(): void {
    this.historyLoading.set(true);
    this.historyError.set('');

    this.recommendationService.getHistory().subscribe({
      next: (items) => {
        this.history.set(items);
        this.historyLoaded.set(true);
        this.historyLoading.set(false);
      },
      error: () => {
        this.history.set([]);
        this.historyError.set('We could not load your travel history. Please try again.');
        this.historyLoading.set(false);
      },
    });
  }

  destinationLabel(recommendation: PersonalizedRecommendation): string {
    const cities = [...new Set(recommendation.cities ?? [])];
    const countries = [...new Set(recommendation.countries ?? [])];
    const destinations = [...cities, ...countries];
    return destinations.length > 0 ? destinations.join(' · ') : 'Destination details available';
  }

  statusLabel(status: string): string {
    return status
      .toLowerCase()
      .split('_')
      .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
      .join(' ');
  }
}
