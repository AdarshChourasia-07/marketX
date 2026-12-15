import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly dark = signal(false);

  constructor() {
    let saved: string | null = null;
    try { saved = localStorage.getItem('mx-theme'); } catch { /* storage unavailable */ }
    const prefersDark = typeof matchMedia !== 'undefined' && matchMedia('(prefers-color-scheme: dark)').matches;
    this.apply(saved ? saved === 'dark' : prefersDark);
  }

  toggle() { this.apply(!this.dark()); }

  private apply(dark: boolean) {
    this.dark.set(dark);
    document.documentElement.classList.toggle('dark', dark);
    try { localStorage.setItem('mx-theme', dark ? 'dark' : 'light'); } catch { /* ignore */ }
  }
}
