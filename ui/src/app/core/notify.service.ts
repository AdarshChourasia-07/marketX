import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { MatSnackBar } from '@angular/material/snack-bar';
import { ApiError } from './models';

/** Short confirmations and errors. Errors say what happened and what to do, using the server's message. */
@Injectable({ providedIn: 'root' })
export class Notify {
  private snack = inject(MatSnackBar);

  ok(message: string) {
    this.snack.open(message, 'Dismiss', { duration: 3500, panelClass: 'mx-snack' });
  }

  error(err: unknown, fallback = 'That did not work. Please try again.') {
    this.snack.open(errorText(err, fallback), 'Dismiss', { duration: 6000, panelClass: 'mx-snack-error' });
  }
}

export function errorText(err: unknown, fallback = 'Something went wrong.'): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return 'Cannot reach MarketX. Check that the services are running.';
    const body = err.error as ApiError | null;
    if (body?.fieldErrors?.length) return body.fieldErrors.map((f) => `${f.field}: ${f.message}`).join('; ');
    if (body?.message) return body.message;
  }
  return fallback;
}

export function errorCode(err: unknown): string | null {
  return err instanceof HttpErrorResponse ? ((err.error as ApiError | null)?.code ?? null) : null;
}
