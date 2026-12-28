import {Component, inject} from '@angular/core';
import {Router, RouterLink} from '@angular/router';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatDividerModule } from '@angular/material/divider';
import {AuthService} from '../../services/auth.service';
import {AsyncPipe} from '@angular/common';
import { ThemeService } from '../../theme/theme.service';
import { BUILD_INFO } from '../../../../build-info';
import { resolveTenantCode } from '../../utils/tenant-route.util';

/** Имена ролей с бэкенда (см. /auth/me: userRole). */
export const TOOLBAR_ROLE = {
  SYS_ADMIN: 'SYS_ADMIN',
  TNT_ADMIN: 'TNT_ADMIN',
  GROUP_ADMIN: 'GROUP_ADMIN',
  PRODUCT_ADMIN: 'PRODUCT_ADMIN',  
  ACCOUNT: 'ACCOUNT',
  SUB: 'SUB',
} as const;

@Component({
  selector: 'app-toolbar',
  imports: [MatToolbarModule, MatButtonModule, MatIconModule, MatMenuModule, MatDividerModule, RouterLink, AsyncPipe],
  templateUrl: './toolbar.component.html',
  styleUrls: ['./toolbar.component.scss']
})
export class ToolbarComponent {
  /** Для шаблона: `@if (hasRole(TOOLBAR_ROLE.SYS_ADMIN))`. */
  readonly TOOLBAR_ROLE = TOOLBAR_ROLE;

  authService = inject(AuthService);
  router = inject(Router);
  themeService = inject(ThemeService);

  /** Удобно в шаблоне рядом с {@link currentUser$} — перерисовка при смене пользователя. */
  hasRole(role: string): boolean {
    return this.authService.hasRole(role);
  }

  hasAnyRole(roles: string[]): boolean {
    return this.authService.hasAnyRole(roles);
  }

  login(): void {
    const tenant = this.tenantCode;
    if (!tenant) {
      return;
    }
    this.router.navigate(['/', tenant, 'login']);
  }

  logout(): void {
    const tenant = this.tenantCode;
    this.authService.logout();
    if (tenant) {
      this.router.navigate(['/', tenant, 'login']);
    }
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  navigateToProfile(): void {
    const tenant = this.tenantCode;
    if (!tenant) {
      return;
    }
    this.router.navigate(['/', tenant, 'user_profile']);
  }

  setAccountId(accountId: number): void {
    this.authService.setAccountId(accountId);
    this.authService.getCurrentUser().subscribe();
  }

  isCurrentAccount(accountId: number): boolean {
    const currentAccountId = this.authService.getAccountId();
    return currentAccountId !== null && currentAccountId === accountId;
  }

  get tenantCode() {
    return resolveTenantCode(this.authService.tenant);
  }
  get currentUser$() {
    return this.authService.currentUser$;
  }

  get isDarkMode(): boolean {
    return this.themeService.isDarkMode;
  }

  readonly buildInfo = BUILD_INFO;

  get buildLabel(): string {
    const date = new Date(this.buildInfo.builtAt);
    if (Number.isNaN(date.getTime())) {
      return this.buildInfo.builtAt;
    }
    return date.toLocaleString('ru-RU', {
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  }
}
