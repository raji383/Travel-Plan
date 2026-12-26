import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class CheckoutRedirectService {
  go(url: string): void {
    window.location.assign(url);
  }
}
