
import { Component, inject } from '@angular/core';
import {
  HttpClient,
  HttpEventType,
  HttpDownloadProgressEvent
} from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { AsyncPipe } from '@angular/common';
import {
  Observable,
  catchError,
  finalize,
  of,
  map
} from 'rxjs';
import { MarkdownComponent } from 'ngx-markdown';
import { LoadingService } from '../services/loading';

type StreamResponse = {
  type: 'Sent' | 'Response' | 'Other' | 'Error';
  content?: string;
  data?: unknown;
};

@Component({
  selector: 'app-bot-ui',
  standalone: true,
  imports: [
    FormsModule,
    AsyncPipe,
    MarkdownComponent
  ],
  templateUrl: './bot-ui.html',
  styleUrl: './bot-ui.css'
})
export class BotUi {
  query = '';

  private http = inject(HttpClient);
  public loadingService = inject(LoadingService);

  response$!: Observable<string>;
  streamResponse$!: Observable<StreamResponse>;

  // Requête classique : reçoit la réponse complète
  askAgent(): void {
    const question = this.query.trim();

    if (!question || this.loadingService.isLoading()) {
      return;
    }

    this.loadingService.loading.set(true);

    this.response$ = this.http.get(
      'http://localhost:9999/ebank-bot/chat',
      {
        params: { query: question },
        responseType: 'text'
      }
    ).pipe(
      catchError((error) => {
        console.error('Erreur chatbot :', error);

        return of(
          `Une erreur est survenue (${error.status}). Vérifiez les logs du serveur EBANK-BOT.`
        );
      }),
      finalize(() => {
        this.loadingService.loading.set(false);
      })
    );
  }

  // Requête avec suivi de la progression de téléchargement
  askAgentStream(): void {
    const question = this.query.trim();

    if (!question || this.loadingService.isLoading()) {
      return;
    }

    this.loadingService.loading.set(true);

    this.streamResponse$ = this.http.get(
      'http://localhost:9999/ebank-bot/chatStream',
      {
        params: { query: question },
        responseType: 'text',
        observe: 'events',
        reportProgress: true
      }
    ).pipe(
      map((event): StreamResponse => {
        switch (event.type) {
          case HttpEventType.Sent:
            return { type: 'Sent' };

          case HttpEventType.DownloadProgress:
            return {
              type: 'Response',
              content:
                (event as HttpDownloadProgressEvent).partialText ?? ''
            };

          case HttpEventType.Response:
            return {
              type: 'Response',
              content: event.body ?? ''
            };

          default:
            return {
              type: 'Other',
              data: event
            };
        }
      }),
      catchError((error) => {
        console.error('Erreur streaming chatbot :', error);

        return of({
          type: 'Error',
          content: `Erreur HTTP ${error.status}. Vérifiez les logs du serveur EBANK-BOT.`
        } as StreamResponse);
      }),
      finalize(() => {
        this.loadingService.loading.set(false);
      })
    );
  }
}
