
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { CreditService, CreditDashboard } from '../services/credit.service';
import { CreditRequest } from '../model/credit-request.model';

@Component({
  selector: 'app-advisor-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './advisor-dashboard.html',
  styleUrl: './advisor-dashboard.css'
})
export class AdvisorDashboard implements OnInit {

  private readonly creditService = inject(CreditService);

  requests: CreditRequest[] = [];
  dashboard: CreditDashboard | null = null;

  loading = false;
  errorMessage = '';
  successMessage = '';

  filterFrom = '';
  filterTo = '';

  selectedReference = '';
  selectedDecision: 'ACCEPTED' | 'REJECTED' = 'ACCEPTED';
  decisionReason = '';
  submitting = false;

  ngOnInit(): void {
    this.loadRequests();
    this.loadDashboard();
  }

  loadRequests(): void {
    this.loading = true;
    this.creditService.getAllRequests().subscribe({
      next: data => {
        this.requests = data;
        this.loading = false;
      },
      error: () => {
        this.errorMessage = 'Impossible de charger les demandes.';
        this.loading = false;
      }
    });
  }

  loadDashboard(): void {
    this.creditService.getDashboard(
      this.filterFrom || undefined,
      this.filterTo || undefined
    ).subscribe({
      next: data => this.dashboard = data,
      error: () => this.errorMessage = 'Impossible de charger les statistiques.'
    });
  }

  applyFilters(): void {
    if (this.filterFrom && this.filterTo &&
      this.filterFrom > this.filterTo) {
      this.errorMessage = 'La date de début doit précéder la date de fin.';
      return;
    }

    this.errorMessage = '';
    this.loadDashboard();
  }

  openDecision(request: CreditRequest, decision: 'ACCEPTED' | 'REJECTED'): void {
    this.selectedReference = request.reference;
    this.selectedDecision = decision;
    this.decisionReason = '';
    this.successMessage = '';
    this.errorMessage = '';
  }

  confirmDecision(): void {
    if (!this.selectedReference || this.submitting) {
      return;
    }

    if (this.selectedDecision === 'REJECTED' &&
      !this.decisionReason.trim()) {
      this.errorMessage = 'Le motif du refus est obligatoire.';
      return;
    }

    this.submitting = true;
    this.errorMessage = '';

    this.creditService.decideRequest(
      this.selectedReference,
      this.selectedDecision,
      this.decisionReason.trim()
    ).subscribe({
      next: () => {
        this.successMessage = 'La décision a été enregistrée.';
        this.selectedReference = '';
        this.submitting = false;
        this.loadRequests();
        this.loadDashboard();
      },
      error: error => {
        this.errorMessage =
          error.error?.message ?? 'Erreur lors de la décision.';
        this.submitting = false;
      }
    });
  }

  cancelDecision(): void {
    this.selectedReference = '';
    this.decisionReason = '';
  }
}
