import { Injectable } from '@angular/core';

import { environment } from '../../../environments/environment';
import { TokenResponse } from '../models/token-response.model';

export interface JwtClaims {
  sub?: string;
  exp?: number;
  preferred_username?: string;
  email?: string;
  realm_access?: {
    roles?: string[];
  };
  resource_access?: Record<string, { roles?: string[] }>;
}

@Injectable({ providedIn: 'root' })
export class TokenStorageService {
  private readonly accessTokenKey = `${environment.authStoragePrefix}.access_token`;
  private readonly refreshTokenKey = `${environment.authStoragePrefix}.refresh_token`;

  save(tokens: TokenResponse): void {
    this.safeSessionStorage()?.setItem(this.accessTokenKey, tokens.access_token);
    if (tokens.refresh_token) {
      this.safeSessionStorage()?.setItem(this.refreshTokenKey, tokens.refresh_token);
    }
  }

  clear(): void {
    this.safeSessionStorage()?.removeItem(this.accessTokenKey);
    this.safeSessionStorage()?.removeItem(this.refreshTokenKey);
  }

  getAccessToken(): string | null {
    return this.safeSessionStorage()?.getItem(this.accessTokenKey) ?? null;
  }

  getRefreshToken(): string | null {
    return this.safeSessionStorage()?.getItem(this.refreshTokenKey) ?? null;
  }

  decodeAccessToken(): JwtClaims | null {
    const token = this.getAccessToken();
    return token ? this.decodeJwt(token) : null;
  }

  isAccessTokenExpired(skewSeconds = 30): boolean {
    const claims = this.decodeAccessToken();
    if (!claims?.exp) {
      return true;
    }
    const expiresAtMs = claims.exp * 1000;
    return Date.now() + skewSeconds * 1000 >= expiresAtMs;
  }

  private decodeJwt(token: string): JwtClaims | null {
    const [, payload] = token.split('.');
    if (!payload) {
      return null;
    }

    try {
      const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
      const padded = normalized.padEnd(normalized.length + (4 - normalized.length % 4) % 4, '=');
      return JSON.parse(window.atob(padded)) as JwtClaims;
    } catch {
      return null;
    }
  }

  private safeSessionStorage(): Storage | null {
    try {
      return typeof window === 'undefined' ? null : window.sessionStorage;
    } catch {
      return null;
    }
  }
}

