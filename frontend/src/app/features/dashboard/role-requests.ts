import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { AdminService, RoleChangeRequest } from '../../core/services/admin.service';

@Component({
  selector: 'app-role-requests',
  template: `
    <section class="requests">
      <h2>Travel manager requests</h2>
      @if (message()) { <p role="status">{{ message() }}</p> }
      @if (loading()) { <p>Loading requests…</p> }
      @else if (!requests().length) { <p>No role change requests.</p> }
      @else {
        @for (request of requests(); track request.id) {
          <article class="request-card">
            <div>
              @if (request.travelerExists === false) {
                <h3>Deleted traveler</h3><p>Account {{ request.travelerId }} no longer exists.</p>
              } @else {
                <h3>{{ request.firstName }} {{ request.lastName }}</h3><p>{{ request.email }}</p>
              }
              <small>Submitted {{ request.createdAt | date:'medium' }} · {{ request.status }}</small>
            </div>
            @if (request.status === 'PENDING') {
              <div class="actions">
                @if (request.travelerExists !== false) {
                  <button type="button" (click)="review(request, true)">Approve</button>
                }
                <button type="button" class="reject" (click)="review(request, false)">{{ request.travelerExists === false ? 'Close request' : 'Reject' }}</button>
              </div>
            }
          </article>
        }
      }
    </section>
  `,
  styles: [`.requests{display:grid;gap:14px}.request-card{display:flex;justify-content:space-between;align-items:center;gap:16px;padding:18px;border:1px solid #e5eaf2;border-radius:12px;background:white}.request-card h3,.request-card p{margin:0 0 5px}.request-card small{color:#68758a}.actions{display:flex;gap:8px}button{border:0;border-radius:8px;padding:9px 14px;background:#2563eb;color:white;font-weight:700;cursor:pointer}.reject{background:#e5eaf2;color:#344054}@media(max-width:600px){.request-card{align-items:flex-start;flex-direction:column}}`],
  imports: [DatePipe],
})
export class RoleRequests {
  private readonly admin = inject(AdminService);
  readonly requests = signal<RoleChangeRequest[]>([]);
  readonly loading = signal(true);
  readonly message = signal('');

  constructor() { this.load(); }

  load(): void {
    this.loading.set(true);
    this.admin.getRoleChangeRequests().subscribe({
      next: requests => { this.requests.set(requests); this.loading.set(false); },
      error: () => { this.message.set('Could not load role requests.'); this.loading.set(false); },
    });
  }

  review(request: RoleChangeRequest, approve: boolean): void {
    this.admin.reviewRoleChangeRequest(request.id, approve).subscribe({
      next: () => { this.message.set(approve ? 'Request approved.' : request.travelerExists === false ? 'Deleted traveler request closed.' : 'Request rejected.'); this.load(); },
      error: () => this.message.set('Could not update this request.'),
    });
  }
}
