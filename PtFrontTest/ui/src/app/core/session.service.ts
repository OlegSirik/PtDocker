import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { SessionView } from './models';

@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly http = inject(HttpClient);

  readonly user = signal<SessionView | null>(null);

  async ensure(): Promise<boolean> {
    if (this.user()?.authenticated) {
      return true;
    }
    try {
      const session = await firstValueFrom(this.http.get<SessionView>('/bff/session'));
      if (session?.authenticated) {
        this.user.set(session);
        return true;
      }
    } catch {
      this.user.set(null);
    }
    return false;
  }

  async login(body: {
    tenantCode: string;
    clientId: string;
    userLogin: string;
    password: string;
  }): Promise<SessionView> {
    const session = await firstValueFrom(this.http.post<SessionView>('/bff/login', body));
    this.user.set(session);
    return session;
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post('/bff/logout', null));
    } catch {
      /* сессия всё равно сбрасывается локально */
    }
    this.user.set(null);
  }
}
