
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  CreditRequest,
  CreateCreditRequest
} from '../model/credit-request.model';

// Statistiques retournées par le backend
export interface CreditDashboard {
  pending: number;
  accepted: number;
  rejected: number;
  averageDecisionDelayMinutes: number | null;
  periodFrom: string | null;
  periodTo: string | null;
}

@Injectable({
  providedIn: 'root'
})
export class CreditService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl =
    'http://localhost:9999/credit-service/credit-requests';

  // ==========================================
  // ESPACE CLIENT
  // ==========================================

  /**
   * Créer une nouvelle demande de crédit.
   * Le customerId est déterminé côté backend
   * à partir du token Keycloak.
   */
  createRequest(
    data: CreateCreditRequest
  ): Observable<CreditRequest> {

    return this.http.post<CreditRequest>(
      this.apiUrl,
      data
    );
  }

  /**
   * Récupérer uniquement les demandes
   * du client actuellement connecté.
   */
  getMyRequests(): Observable<CreditRequest[]> {

    return this.http.get<CreditRequest[]>(
      `${this.apiUrl}/me`
    );
  }

  // ==========================================
  // ESPACE CONSEILLER
  // ==========================================

  /**
   * Récupérer toutes les demandes de crédit.
   * Accessible uniquement au rôle CONSEILLER.
   */
  getAllRequests(): Observable<CreditRequest[]> {

    return this.http.get<CreditRequest[]>(
      this.apiUrl
    );
  }

  /**
   * Accepter ou refuser une demande.
   * Le motif est obligatoire en cas de refus.
   */
  decideRequest(
    reference: string,
    decision: 'ACCEPTED' | 'REJECTED',
    reason: string
  ): Observable<CreditRequest> {

    return this.http.put<CreditRequest>(
      `${this.apiUrl}/${encodeURIComponent(reference)}/decision`,
      {
        decision,
        reason
      }
    );
  }

  /**
   * Récupérer les statistiques du tableau de bord.
   * Les filtres portent sur la date de dépôt.
   */
  getDashboard(
    from?: string,
    to?: string
  ): Observable<CreditDashboard> {

    let params = new HttpParams();

    if (from) {
      params = params.set('from', from);
    }

    if (to) {
      params = params.set('to', to);
    }

    return this.http.get<CreditDashboard>(
      `${this.apiUrl}/dashboard`,
      { params }
    );
  }
}
