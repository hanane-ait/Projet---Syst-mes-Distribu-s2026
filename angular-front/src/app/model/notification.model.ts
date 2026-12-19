
export type NotificationDecision = 'ACCEPTED' | 'REJECTED';

export interface CreditNotification {
  id: number;
  eventId: string;
  customerId: string;
  creditReference: string;
  decision: NotificationDecision;
  message: string | null;
  createdAt: string;
}
