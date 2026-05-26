import { HttpClient, HttpHeaders } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, finalize, Observable, shareReplay, tap, throwError } from 'rxjs';

import { environment } from '../../../environments/environment';
import { LoginRequest } from '../models/login-request.model';
import { TokenResponse } from '../models/token-response.model';
import { JwtClaims, TokenStorageService } from './token-storage.service';

export interface AuthUser {
  username: string;

  email?: string;
  roles: string[];
}

export interface AuthState {
  authenticated: boolean;
  user: AuthUser | null;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly tokenStorage = inject(TokenStorageService);

  private refreshInFlight$?: Observable<TokenResponse>;
  private readonly state = signal<AuthState>(this.buildStateFromStorage());

  readonly isAuthenticated = computed(() => this.state().authenticated);
  readonly currentUser = computed(() => this.state().user);
  readonly roles = computed(() => this.state().user?.roles ?? []);

  login(request: LoginRequest): Observable<TokenResponse> {
    const body = new URLSearchParams();
    body.set('grant_type', 'password');
    body.set('client_id', environment.keycloak.clientId);
    body.set('username', request.username.trim());
    body.set('password', request.password);

    return this.http.post<TokenResponse>(environment.keycloak.tokenEndpoint, body.toString(), {
      headers: new HttpHeaders({
        'Content-Type': 'application/x-www-form-urlencoded'
      })
    }).pipe(
      tap((tokens) => this.acceptTokens(tokens))
    );
  }

  refreshToken(): Observable<TokenResponse> {
    const refreshToken = this.tokenStorage.getRefreshToken();
    if (!refreshToken) {
      return throwError(() => new Error('No refresh token is available'));
    }

    if (!this.refreshInFlight$) {
      const body = new URLSearchParams();
      body.set('grant_type', 'refresh_token');
      body.set('client_id', environment.keycloak.clientId);
      body.set('refresh_token', refreshToken);

      this.refreshInFlight$ = this.http.post<TokenResponse>(environment.keycloak.tokenEndpoint, body.toString(), {
        headers: new HttpHeaders({
          'Content-Type': 'application/x-www-form-urlencoded'
        })
      }).pipe(
        tap((tokens) => this.acceptTokens(tokens)),
        finalize(() => {
          this.refreshInFlight$ = undefined;
        }),
        shareReplay({ bufferSize: 1, refCount: false })
      );
    }

    return this.refreshInFlight$;
  }

  logout(redirect = true): void {
    this.tokenStorage.clear();
    this.state.set({ authenticated: false, user: null });
    if (redirect) {
      void this.router.navigate(['/login']);
    }
  }

  getAccessToken(): string | null {
    return this.tokenStorage.getAccessToken();
  }

  shouldRefreshAccessToken(): boolean {
    return this.isAuthenticated() && this.tokenStorage.isAccessTokenExpired();
  }

  hasAnyRole(requiredRoles: string[]): boolean {
    const userRoles = new Set(this.roles());
    return requiredRoles.some((role) => userRoles.has(role));
  }

  private acceptTokens(tokens: TokenResponse): void {
    this.tokenStorage.save(tokens);
    this.state.set(this.buildStateFromStorage());
  }

  private buildStateFromStorage(): AuthState {
    const token = this.tokenStorage.getAccessToken();
    if (!token || this.tokenStorage.isAccessTokenExpired(0)) {
      this.tokenStorage.clear();
      return { authenticated: false, user: null };
    }

    const claims = this.tokenStorage.decodeAccessToken();
    if (!claims) {
      return { authenticated: false, user: null };
    }

    return {
      authenticated: true,
      user: {
        username: claims.preferred_username ?? claims.sub ?? 'unknown',
        email: claims.email,
        roles: this.extractRoles(claims)
      }
    };
  }

  private extractRoles(claims: JwtClaims): string[] {
    const realmRoles = claims.realm_access?.roles ?? [];
    const clientRoles = claims.resource_access?.[environment.keycloak.clientId]?.roles ?? [];
    return Array.from(new Set([...realmRoles, ...clientRoles])).sort();
  }
}

