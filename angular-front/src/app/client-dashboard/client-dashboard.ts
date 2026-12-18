
import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';

import { CreditService } from '../services/credit.service';
import { CreditRequest } from '../model/credit-request.model';

@Component({
  selector: 'app-client-dashboard',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './client-dashboard.html',
  styleUrl: './client-dashboard.css'
})
export class ClientDashboard implements OnInit {

  private readonly fb = inject(FormBuilder);
  private readonly creditService = inject(CreditService);

  requests: CreditRequest[] = [];
  loading = false;
  submitting = false;
  errorMessage = '';
  successMessage = '';
  createdReference = '';

  creditForm = this.fb.nonNullable.group({
    amount: [1000, [Validators.required, Validators.min(100)]],
    durationMonths: [12, [
      Validators.required,
      Validators.min(1),
      Validators.max(360)
    ]]
  });

  ngOnInit(): void {
    this.loadRequests();
  }

  loadRequests(): void {
    this.loading = true;
    this.errorMessage = '';

    this.creditService.getMyRequests().subscribe({
      next: (data) => {
        this.requests = data;
        this.loading = false;
      },
      error: () => {
        this.errorMessage = 'Impossible de charger vos demandes.';
        this.loading = false;
      }
    });
  }

  submitRequest(): void {
    if (this.creditForm.invalid || this.submitting) {
      this.creditForm.markAllAsTouched();
      return;
    }

    this.submitting = true;
    this.errorMessage = '';
    this.successMessage = '';
    this.createdReference = '';

    this.creditService.createRequest(this.creditForm.getRawValue()).subscribe({
      next: (request) => {
        this.createdReference = request.reference;
        this.successMessage = 'Votre demande a été enregistrée avec succès.';
        this.submitting = false;
        this.creditForm.reset({
          amount: 1000,
          durationMonths: 12
        });
        this.loadRequests();
      },
      error: (error) => {
        this.errorMessage =
          error.error?.message ?? 'Une erreur est survenue lors de la création.';
        this.submitting = false;
      }
    });
  }

  statusLabel(status: string): string {
    switch (status) {
      case 'PENDING': return 'En attente';
      case 'ACCEPTED': return 'Acceptée';
      case 'REJECTED': return 'Refusée';
      default: return status;
    }
  }
}
