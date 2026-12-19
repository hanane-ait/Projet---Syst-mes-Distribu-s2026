
import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { CreditNotification } from '../model/notification.model';

@Injectable({
  providedIn: 'root'
})
export class NotificationService {

  private readonly http = inject(HttpClient);

  private readonly apiUrl =
    'http://localhost:9999/notification-service/notifications';

  getMyNotifications(): Observable<CreditNotification[]> {
    return this.http.get<CreditNotification[]>(`${this.apiUrl}/me`);
  }
}
