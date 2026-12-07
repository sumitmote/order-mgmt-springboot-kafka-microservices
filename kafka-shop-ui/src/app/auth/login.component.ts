import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, RouterLink],
  styles: [`
    :host { display: flex; justify-content: center; padding: 48px 16px; }
    .card { width: 100%; max-width: 380px; background: #fff; border-radius: 12px; padding: 28px; box-shadow: 0 4px 18px rgba(0,0,0,.08); }
    h1 { margin: 0 0 18px; font-size: 22px; }
    label { display: block; font-size: 13px; margin: 12px 0 4px; color: #444; }
    input { width: 100%; box-sizing: border-box; padding: 9px 10px; border: 1px solid #ccc; border-radius: 6px; }
    button { width: 100%; margin-top: 18px; padding: 10px; border: 0; border-radius: 6px; background: #2b6cb0; color: #fff; cursor: pointer; }
    button:disabled { opacity: .6; cursor: default; }
    .error { color: #c53030; font-size: 13px; margin-top: 10px; }
    .divider { text-align: center; color: #888; font-size: 12px; margin: 18px 0 8px; }
    .oauth a { display: block; text-align: center; padding: 9px; margin-top: 8px; border: 1px solid #ccc; border-radius: 6px; color: #222; text-decoration: none; }
    .switch { text-align: center; font-size: 13px; margin-top: 16px; }
  `],
  template: `
    <form class="card" (ngSubmit)="submit()">
      <h1>Sign in</h1>
      <label for="login-username">Username</label>
      <input id="login-username" name="username" [(ngModel)]="username" required autocomplete="username" />
      <label for="login-password">Password</label>
      <input id="login-password" name="password" type="password" [(ngModel)]="password" required autocomplete="current-password" />
      @if (error()) { <div class="error">{{ error() }}</div> }
      <button type="submit" [disabled]="busy()">{{ busy() ? 'Signing in…' : 'Sign in' }}</button>

      <div class="divider">or continue with</div>
      <div class="oauth">
        <a href="/oauth2/authorization/google">Google</a>
        <a href="/oauth2/authorization/slack">Slack</a>
      </div>
      <div class="switch">No account? <a routerLink="/register">Create one</a></div>
    </form>
  `
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected username = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.auth.login(this.username.trim(), this.password).subscribe({
      next: () => {
        this.busy.set(false);
        this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') || '/shop');
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(err.status === 401 ? 'Wrong username or password' : 'Could not sign in. Please try again.');
      }
    });
  }
}
