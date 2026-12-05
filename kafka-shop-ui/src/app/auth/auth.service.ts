import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, finalize, share, tap } from 'rxjs';

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
}

export interface SessionUser {
  username: string;
  roles: string[];
}

const ACCESS_KEY = 'kso.accessToken';
const REFRESH_KEY = 'kso.refreshToken';

/** Reads the username and roles from the access token payload (not verified here; services verify it). */
function readSession(): SessionUser | null {
  const token = localStorage.getItem(ACCESS_KEY);
  if (!token) return null;
  try {
    const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const payload = JSON.parse(atob(base64));
    return { username: payload.sub, roles: payload.roles ?? [] };
  } catch {
    return null;
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private refreshInFlight: Observable<TokenResponse> | null = null;

  private readonly session = signal<SessionUser | null>(readSession());
  readonly user = this.session.asReadonly();
  readonly isLoggedIn = computed(() => this.session() !== null);
  readonly username = computed(() => this.session()?.username ?? '');
  readonly isAdmin = computed(() => this.session()?.roles.includes('ROLE_ADMIN') ?? false);

  get accessToken(): string | null {
    return localStorage.getItem(ACCESS_KEY);
  }

  get refreshToken(): string | null {
    return localStorage.getItem(REFRESH_KEY);
  }

  login(username: string, password: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/login', { username, password })
      .pipe(tap(tokens => this.store(tokens)));
  }

  register(username: string, email: string, password: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/register', { username, email, password })
      .pipe(tap(tokens => this.store(tokens)));
  }

  /**
   * Exchanges the refresh token for a new pair. Concurrent callers share one request,
   * because refresh tokens are single-use and a second call would fail.
   */
  refresh(): Observable<TokenResponse> {
    if (!this.refreshInFlight) {
      this.refreshInFlight = this.http.post<TokenResponse>('/api/auth/refresh', { refreshToken: this.refreshToken })
        .pipe(
          tap(tokens => this.store(tokens)),
          finalize(() => this.refreshInFlight = null),
          share());
    }
    return this.refreshInFlight;
  }

  /** Stores the tokens that auth-service puts in the URL fragment after Google or Slack sign-in. */
  storeFromFragment(fragment: string): boolean {
    const params = new URLSearchParams(fragment);
    const accessToken = params.get('access_token');
    const refreshToken = params.get('refresh_token');
    if (!accessToken || !refreshToken) return false;
    this.store({ accessToken, refreshToken, tokenType: 'Bearer', expiresIn: Number(params.get('expires_in')) || 0 });
    return this.isLoggedIn();
  }

  logout(): void {
    const refreshToken = this.refreshToken;
    if (refreshToken) {
      this.http.post('/api/auth/logout', { refreshToken }).subscribe({ error: () => {} });
    }
    this.clear();
    this.router.navigateByUrl('/login');
  }

  clear(): void {
    localStorage.removeItem(ACCESS_KEY);
    localStorage.removeItem(REFRESH_KEY);
    this.session.set(null);
  }

  private store(tokens: TokenResponse): void {
    localStorage.setItem(ACCESS_KEY, tokens.accessToken);
    localStorage.setItem(REFRESH_KEY, tokens.refreshToken);
    this.session.set(readSession());
  }
}
