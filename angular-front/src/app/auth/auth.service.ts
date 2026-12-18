
import { Injectable } from '@angular/core';
import Keycloak from 'keycloak-js';

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly keycloak = new Keycloak({
    url: 'http://localhost:8080',
    realm: 'ebank-realm',
    clientId: 'ebank-angular'
  });

  async initialize(): Promise<boolean> {
    return this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false
    });
  }

  get isAuthenticated(): boolean {
    return this.keycloak.authenticated === true;
  }

  get username(): string {
    return this.keycloak.tokenParsed?.['preferred_username'] ?? '';
  }

  get roles(): string[] {
    const realmAccess = this.keycloak.tokenParsed?.['realm_access'] as
      { roles?: string[] } | undefined;

    return realmAccess?.roles ?? [];
  }

  hasRole(role: string): boolean {
    return this.roles.includes(role);
  }

  async getValidToken(): Promise<string | null> {
    if (!this.isAuthenticated) {
      return null;
    }

    await this.keycloak.updateToken(30);
    return this.keycloak.token ?? null;
  }

  logout(): void {
    void this.keycloak.logout({
      redirectUri: window.location.origin
    });
  }
}
