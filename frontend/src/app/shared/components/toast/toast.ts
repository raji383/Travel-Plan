import { Component, inject } from '@angular/core';
import { ErrorMessage } from '../../../core/services/error-message';

@Component({
  selector: 'app-error-snackbar',
  standalone: true,
  templateUrl: './toast.html',
  styleUrl: './toast.css',
})
export class Toast {
  readonly errorMessage = inject(ErrorMessage);
}
