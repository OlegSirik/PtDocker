import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { TuiButton, TuiInput, TuiTextfield, TuiTitle } from '@taiga-ui/core';

import { apiError } from '../../core/catalog.service';
import { SessionService } from '../../core/session.service';

@Component({
  selector: 'app-login',
  imports: [FormsModule, TuiButton, TuiInput, TuiTextfield, TuiTitle],
  templateUrl: './login.component.html',
})
export class LoginComponent {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  tenant = '';
  clientId = '';
  userLogin = '';
  password = '';
  readonly error = signal('');
  readonly pending = signal(false);

  async submit(): Promise<void> {
    this.error.set('');
    this.pending.set(true);
    try {
      await this.session.login({
        tenantCode: this.tenant.trim(),
        clientId: this.clientId.trim(),
        userLogin: this.userLogin.trim(),
        password: this.password,
      });
      await this.router.navigate(['/products']);
    } catch (err) {
      this.error.set(apiError(err, 'Не удалось войти'));
    } finally {
      this.pending.set(false);
    }
  }
}
