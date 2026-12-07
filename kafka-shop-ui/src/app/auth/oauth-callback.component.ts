import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

/** Receives the tokens after Google or Slack sign-in (auth-service redirects here with them in the fragment). */
@Component({
  selector: 'app-oauth-callback',
  imports: [RouterLink],
  template: `
    @if (failed()) {
      <p style="text-align:center;padding:32px">Sign-in did not complete. <a routerLink="/login">Try again</a></p>
    } @else {
      <p style="text-align:center;padding:32px">Signing you in…</p>
    }
  `
})
export class OAuthCallbackComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly failed = signal(false);

  constructor() {
    const fragment = window.location.hash.replace(/^#/, '');
    if (this.auth.storeFromFragment(fragment)) {
      // Remove the tokens from the address bar before anything else runs.
      history.replaceState(null, '', '/oauth2/callback');
      this.router.navigateByUrl('/shop');
    } else {
      this.failed.set(true);
    }
  }
}
