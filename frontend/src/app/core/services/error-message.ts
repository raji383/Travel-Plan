import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';

const DEFAULT_ERROR_MESSAGE = 'Something went wrong. Please try again.';
const MESSAGE_DURATION_MS = 5000;

@Injectable({ providedIn: 'root' })
export class ErrorMessage {
  readonly currentMessage = signal<string | null>(null);

  private timeoutId: ReturnType<typeof setTimeout> | undefined;

  show(error: unknown): void {
    const body = error instanceof HttpErrorResponse ? error.error : error;
    this.currentMessage.set(this.getBackendMessage(body) ?? DEFAULT_ERROR_MESSAGE);

    if (this.timeoutId !== undefined) {
      clearTimeout(this.timeoutId);
    }

    this.timeoutId = setTimeout(() => {
      this.currentMessage.set(null);
      this.timeoutId = undefined;
    }, MESSAGE_DURATION_MS);
  }

  dismiss(): void {
    if (this.timeoutId !== undefined) {
      clearTimeout(this.timeoutId);
      this.timeoutId = undefined;
    }
    this.currentMessage.set(null);
  }

  private getBackendMessage(body: unknown): string | undefined {
    if (typeof body === 'string') {
      return body.trim() || undefined;
    }

    if (
      typeof body === 'object' &&
      body !== null &&
      'message' in body &&
      typeof body.message === 'string'
    ) {
      return body.message.trim() || undefined;
    }

    return undefined;
  }
}
