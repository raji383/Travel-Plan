import { Component, OnInit, inject, signal } from '@angular/core';
import { PopularDestination } from '../../models/recommendation';
import { RecommendationService } from '../../../core/services/recommendation-service';

@Component({
  selector: 'app-popular-destinations',
  styleUrl: './popular-destinations.css',
  templateUrl: './popular-destinations.html',
})
export class PopularDestinations implements OnInit {
  readonly destinations = signal<PopularDestination[]>([]);
  readonly isLoading = signal(true);
  readonly loadError = signal(false);

  private readonly recommendationService = inject(RecommendationService);

  ngOnInit(): void {
    this.fetchDestinations();
  }

  fetchDestinations(): void {
    this.isLoading.set(true);
    this.loadError.set(false);

    this.recommendationService.getPopularDestinations().subscribe({
      next: (destinations) => {
        this.destinations.set(destinations);
        this.isLoading.set(false);
      },
      error: () => {
        this.destinations.set([]);
        this.loadError.set(true);
        this.isLoading.set(false);
      },
    });
  }

  popularityPercent(total: number): number {
    const highestTotal = Math.max(...this.destinations().map((destination) => destination.total));
    return highestTotal > 0 ? (total / highestTotal) * 100 : 0;
  }
}
