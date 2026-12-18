
import { inject } from '@angular/core';
import {
  HttpInterceptorFn
} from '@angular/common/http';
import { from, switchMap } from 'rxjs';
import { AuthService } from '../auth/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {

  const authService = inject(AuthService);

  // Ajouter le JWT uniquement aux requêtes passant par le Gateway.
  if (!req.url.startsWith('http://localhost:9999/')) {
    return next(req);
  }

  return from(authService.getValidToken()).pipe(
    switchMap(token => {

      if (!token) {
        return next(req);
      }

      const authenticatedRequest = req.clone({
        setHeaders: {
          Authorization: `Bearer ${token}`
        }
      });

      return next(authenticatedRequest);
    })
  );
};
