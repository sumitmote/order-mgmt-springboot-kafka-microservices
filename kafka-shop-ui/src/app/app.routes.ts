import { Routes } from '@angular/router';
import { authGuard } from './auth/auth.guard';
import { LoginComponent } from './auth/login.component';
import { OAuthCallbackComponent } from './auth/oauth-callback.component';
import { RegisterComponent } from './auth/register.component';
import { Shop } from './shop/shop';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'shop' },
  { path: 'login', component: LoginComponent },
  { path: 'register', component: RegisterComponent },
  { path: 'oauth2/callback', component: OAuthCallbackComponent },
  { path: 'shop', component: Shop, canActivate: [authGuard] },
  { path: '**', redirectTo: '' }
];
