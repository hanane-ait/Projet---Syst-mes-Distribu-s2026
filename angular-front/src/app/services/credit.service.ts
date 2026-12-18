
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  CreditRequest,
  CreateCreditRequest
} from '../model/credit-request.model';

@Injectable({
  providedIn: 'root'
})
export class CreditService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl =
    'http://localhost:9999/credit-service/credit-requests';

  // Création d'une demande depuis Angular.
  createRequest(data: CreateCreditRequest): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(this.apiUrl, data);
  }

  // Récupération des demandes du client connecté.
  getMyRequests(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${this.apiUrl}/me`);
  }
}
