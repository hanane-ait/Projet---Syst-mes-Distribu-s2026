
import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const roleGuard: CanActivateFn = (route) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  const requiredRole = route.data['role'] as string;

  if (!authService.isAuthenticated) {
    return false;
  }

  if (authService.hasRole(requiredRole)) {
    return true;
  }

  // Redirection selon le rôle de l'utilisateur.
  if (authService.hasRole('CONSEILLER')) {
    return router.createUrlTree(['/advisor']);
  }

  if (authService.hasRole('CLIENT')) {
    return router.createUrlTree(['/client']);
  }

  return router.createUrlTree(['/']);
};
