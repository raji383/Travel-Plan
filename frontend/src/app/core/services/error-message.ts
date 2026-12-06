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
      const text = body.trim();
      if (!text) return undefined;

      try {
        return this.getBackendMessage(JSON.parse(text));
      } catch {
        return text;
      }
    }

    if (typeof body === 'object' && body !== null) {
      const message =
        'message' in body && typeof body.message === 'string' ? body.message.trim() : '';
      const details = 'details' in body ? this.formatDetails(body.details) : undefined;
      const parts = [message, details].filter(Boolean);
      return parts.length ? parts.join(' — ') : undefined;
    }

    return undefined;
  }

  private formatDetails(details: unknown): string | undefined {
    if (typeof details === 'string') {
      return details.trim() || undefined;
    }

    if (Array.isArray(details)) {
      const values = details
        .filter((value): value is string => typeof value === 'string')
        .map((value) => value.trim())
        .filter(Boolean);
      return values.length ? values.join('; ') : undefined;
    }

    if (typeof details === 'object' && details !== null) {
      const entries = Object.entries(details).filter(
        (entry): entry is [string, string] => typeof entry[1] === 'string' && !!entry[1].trim(),
      );
      return entries.length
        ? entries.map(([key, value]) => `${key}: ${value.trim()}`).join('; ')
        : undefined;
    }

    return undefined;
  }
}
