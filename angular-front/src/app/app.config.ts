
import {
  ApplicationConfig,
  inject,
  provideAppInitializer
} from '@angular/core';

import { provideRouter } from '@angular/router';
import {
  provideHttpClient,
  withInterceptors
} from '@angular/common/http';

import { provideMarkdown } from 'ngx-markdown';

import { routes } from './app.routes';

import { AuthService } from './auth/auth.service';

import { authInterceptor } from './interceptors/auth.interceptor';

import {
  loadingInterceptorInterceptor
} from './interceptors/loading-interceptor-interceptor';

export const appConfig: ApplicationConfig = {

  providers: [

    provideAppInitializer(() => {
      return inject(AuthService).initialize();
    }),

    provideRouter(routes),

    provideHttpClient(
      withInterceptors([
        authInterceptor,
        loadingInterceptorInterceptor
      ])
    ),

    provideMarkdown()
  ]
};
