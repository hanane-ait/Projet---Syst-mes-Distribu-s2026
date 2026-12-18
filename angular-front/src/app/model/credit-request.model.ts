
export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED';

export type RequestSource = 'ANGULAR' | 'TELEGRAM';

export interface CreateCreditRequest {
  amount: number;
  durationMonths: number;
}

export interface CreditRequest {
  reference: string;
  customerId: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  decisionReason: string | null;
  source: RequestSource;
  createdAt: string;
  decidedAt: string | null;
}
