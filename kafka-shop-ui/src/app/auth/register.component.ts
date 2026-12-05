import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-register',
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
    .hint { color: #666; font-size: 12px; margin-top: 4px; }
    .switch { text-align: center; font-size: 13px; margin-top: 16px; }
  `],
  template: `
    <form class="card" (ngSubmit)="submit()">
      <h1>Create account</h1>
      <label for="reg-username">Username</label>
      <input id="reg-username" name="username" [(ngModel)]="username" required minlength="3" maxlength="50" />
      <div class="hint">Use the same name when you place orders.</div>
      <label for="reg-email">Email</label>
      <input id="reg-email" name="email" type="email" [(ngModel)]="email" required />
      <label for="reg-password">Password</label>
      <input id="reg-password" name="password" type="password" [(ngModel)]="password" required minlength="8" autocomplete="new-password" />
      @if (error()) { <div class="error">{{ error() }}</div> }
      <button type="submit" [disabled]="busy()">{{ busy() ? 'Creating…' : 'Create account' }}</button>
      <div class="switch">Already have an account? <a routerLink="/login">Sign in</a></div>
    </form>
  `
})
export class RegisterComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected username = '';
  protected email = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set(null);
    this.auth.register(this.username.trim(), this.email.trim(), this.password).subscribe({
      next: () => {
        this.busy.set(false);
        this.router.navigateByUrl('/shop');
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(err.status === 409
          ? 'That username or email is already in use'
          : 'Could not create the account. Check the fields and try again.');
      }
    });
  }
}
