
import { Routes } from '@angular/router';

import { Accounts } from './accounts/accounts';
import { BotUi } from './bot-ui/bot-ui';
import { ClientDashboard } from './client-dashboard/client-dashboard';
import { AdvisorDashboard } from './advisor-dashboard/advisor-dashboard';
import { roleGuard } from './auth/role.guard';

export const routes: Routes = [
  {
    path: 'client',
    component: ClientDashboard,
    canActivate: [roleGuard],
    data: { role: 'CLIENT' }
  },
  {
    path: 'advisor',
    component: AdvisorDashboard,
    canActivate: [roleGuard],
    data: { role: 'CONSEILLER' }
  },
  { path: 'accounts', component: Accounts },
  { path: 'bot', component: BotUi },
  {
    path: '',
    redirectTo: 'client',
    pathMatch: 'full'
  },
  { path: '**', redirectTo: 'client' }
];
