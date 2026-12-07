import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Auth endpoints that must not carry an access token or trigger a refresh. */
const AUTH_ENDPOINTS = ['/api/auth/login', '/api/auth/register', '/api/auth/refresh', '/api/auth/logout'];

function isAuthEndpoint(url: string): boolean {
  return AUTH_ENDPOINTS.some(path => url.startsWith(path));
}

function withBearer(req: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}

/**
 * Adds the access token to API calls. On a 401 it refreshes once and retries the call;
 * if the refresh fails, the session is cleared and the user goes to the login page.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);

  const token = auth.accessToken;
  const shouldAttach = !!token && req.url.startsWith('/api/') && !isAuthEndpoint(req.url);
  const outgoing = shouldAttach ? withBearer(req, token) : req;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      const unauthorized = error instanceof HttpErrorResponse && error.status === 401;
      if (!unauthorized || isAuthEndpoint(req.url) || !auth.refreshToken) {
        return throwError(() => error);
      }
      return auth.refresh().pipe(
        switchMap(tokens => next(withBearer(req, tokens.accessToken))),
        catchError(refreshError => {
          auth.clear();
          router.navigateByUrl('/login');
          return throwError(() => refreshError);
        }));
    }));
};
