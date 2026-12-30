import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ManagerService } from '../../core/services/manager.service';
import { AuthService } from '../../core/services/auth.service';
import { ManagerRatingsResponse, ManagerStats, PublicManagerProfile } from '../../shared/models/manager';
import { ReportForm } from '../../shared/components/report-form/report-form';

type PageState = 'loading' | 'ready' | 'notfound' | 'failed';

@Component({
  selector: 'app-manager-public-page',
  imports: [DatePipe, DecimalPipe, ReportForm],
  templateUrl: './manager-public-page.html',
  styleUrl: './manager-public-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ManagerPublicPage implements OnInit {
  private readonly managerService = inject(ManagerService);
  private readonly authService = inject(AuthService);
  protected readonly currentUserId = signal<string | null>(null);
  protected readonly currentUserRole = signal('');
  readonly id = input.required<string>();
  protected readonly state = signal<PageState>('loading');
  protected readonly profile = signal<PublicManagerProfile | null>(null);
  protected readonly stats = signal<ManagerStats | null>(null);
  protected readonly ratings = signal<ManagerRatingsResponse | null>(null);
  protected readonly loadingMore = signal(false);

  ngOnInit(): void {
    this.authService.getMe().subscribe({
      next: (user) => {
        this.currentUserId.set(user.id);
        this.currentUserRole.set(user.role);
      },
      error: () => {
        this.currentUserId.set(null);
      },
    });
    this.load();
  }

  protected canReportManager(): boolean {
    return this.currentUserRole() !== 'ADMIN' && this.currentUserId() !== this.id();
  }

  protected load(): void {
    this.state.set('loading');
    this.managerService.getProfile(this.id()).subscribe({
      next: (profile) => {
        this.profile.set(profile);
        this.managerService.getStats(this.id()).subscribe({
          next: (stats) => {
            this.stats.set(stats);
            this.loadRatings(0, false);
          },
          error: (error: HttpErrorResponse) => this.setError(error),
        });
      },
      error: (error: HttpErrorResponse) => this.setError(error),
    });
  }

  protected loadMore(): void {
    const current = this.ratings();
    if (current && current.page + 1 < current.totalPages) {
      this.loadRatings(current.page + 1, true);
    }
  }

  private loadRatings(page: number, append: boolean): void {
    this.loadingMore.set(append);
    this.managerService.getRatings(this.id(), page).subscribe({
      next: (result) => {
        const previous = append ? this.ratings()?.ratings ?? [] : [];
        this.ratings.set({ ...result, ratings: [...previous, ...result.ratings] });
        this.loadingMore.set(false);
        this.state.set('ready');
      },
      error: (error: HttpErrorResponse) => {
        this.loadingMore.set(false);
        this.setError(error);
      },
    });
  }

  private setError(error: HttpErrorResponse): void {
    this.state.set(error.status === 404 ? 'notfound' : 'failed');
  }

  protected fullName(): string {
    const profile = this.profile();
    return profile ? [profile.firstName, profile.lastName].filter(Boolean).join(' ') : '';
  }

  protected initials(): string {
    const profile = this.profile();
    return profile ? `${profile.firstName.charAt(0)}${profile.lastName?.charAt(0) ?? ''}`.toUpperCase() : '';
  }
}
