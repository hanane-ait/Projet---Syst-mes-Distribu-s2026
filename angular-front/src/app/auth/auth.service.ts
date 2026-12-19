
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

  // Initialisation de Keycloak
  async initialize(): Promise<boolean> {
    return this.keycloak.init({
      onLoad: 'login-required',
      redirectUri: window.location.origin + '/',
      pkceMethod: 'S256',
      checkLoginIframe: false
    });
  }

  // Vérifier si l'utilisateur est connecté
  get isAuthenticated(): boolean {
    return this.keycloak.authenticated === true;
  }

  // Récupérer le nom de l'utilisateur
  get username(): string {
    return this.keycloak.tokenParsed?.['preferred_username'] ?? '';
  }

  // Récupérer les rôles Keycloak
  get roles(): string[] {
    const realmAccess = this.keycloak.tokenParsed?.['realm_access'] as
      { roles?: string[] } | undefined;

    return realmAccess?.roles ?? [];
  }

  // Récupérer le customer_id depuis le token
  get customerId(): number | null {
    const id = this.keycloak.tokenParsed?.['customer_id'];

    if (id === undefined || id === null) {
      return null;
    }

    const parsedId = Number(id);

    return Number.isFinite(parsedId) ? parsedId : null;
  }

  // Vérifier si l'utilisateur possède un rôle
  hasRole(role: string): boolean {
    return this.roles.includes(role);
  }

  // Afficher uniquement les informations utiles pour le diagnostic
  displayAuthInfo(): void {
    console.log('Informations utilisateur :', {
      username: this.username,
      roles: this.roles,
      customerId: this.customerId
    });
  }

  // Récupérer un token valide
  async getValidToken(): Promise<string | null> {
    if (!this.isAuthenticated) {
      return null;
    }

    await this.keycloak.updateToken(30);

    return this.keycloak.token ?? null;
  }

  // Déconnexion
  logout(): void {
    void this.keycloak.logout({
      redirectUri: window.location.origin
    });
  }
}
