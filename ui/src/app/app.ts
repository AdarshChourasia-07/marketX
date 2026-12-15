import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { MarketStream } from './core/market-stream.service';
import { ThemeService } from './core/theme.service';
import { UserStream } from './core/user-stream.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  template: '<router-outlet />',
})
export class App {
  constructor() {
    inject(ThemeService);           // applies the saved light/dark theme
    inject(MarketStream).start();   // public price feed, also used on the landing page
    inject(UserStream);             // connects the private feed whenever a user is logged in
  }
}
