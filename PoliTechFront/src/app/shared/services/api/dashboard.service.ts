import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { AuthService } from '../auth.service';

export interface DashboardChartPoint {
  period: string;
  amount: number;
  sum: number;
}

export interface DashboardChartResponse {
  periodType: string;
  points: DashboardChartPoint[];
}

export interface DashboardCard {
  title: string;
  value: string;
  unit?: string | null;
}

export interface DashboardCardsResponse {
  cards: DashboardCard[];
}

export interface DashboardBarPoint {
  label: string;
  amount: number;
  sum: number;
}

export interface DashboardBarResponse {
  points: DashboardBarPoint[];
}

export interface DashboardPortfolioPoint {
  id: number;
  name: string;
  nodeType: string;
  salesCount: number;
  totalSales: number;
  agentCommission: number;
}

export interface DashboardPortfolioResponse {
  points: DashboardPortfolioPoint[];
}

@Injectable({
  providedIn: 'root'
})
export class DashboardService {
  constructor(private http: HttpClient, private authService: AuthService) {}

  getChart(period: string, from?: string, to?: string): Observable<DashboardChartResponse> {
    let params = new HttpParams().set('period', period);
    if (from) {
      params = params.set('from', from);
    }
    if (to) {
      params = params.set('to', to);
    }
    return this.http.get<DashboardChartResponse>(`${this.authService.baseApiUrl}/dashboard/chart`, { params });
  }

  getCards(from?: string, to?: string): Observable<DashboardCardsResponse> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<DashboardCardsResponse>(`${this.authService.baseApiUrl}/dashboard/cards`, { params });
  }

  getChartByProducts(from?: string, to?: string): Observable<DashboardBarResponse> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<DashboardBarResponse>(`${this.authService.baseApiUrl}/dashboard/chart-by-products`, { params });
  }

  getChartByClients(from?: string, to?: string): Observable<DashboardBarResponse> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<DashboardBarResponse>(`${this.authService.baseApiUrl}/dashboard/chart-by-clients`, { params });
  }

  getChartByPortfolios(from?: string, to?: string): Observable<DashboardPortfolioResponse> {
    let params = new HttpParams();
    if (from) params = params.set('from', from);
    if (to) params = params.set('to', to);
    return this.http.get<DashboardPortfolioResponse>(`${this.authService.baseApiUrl}/dashboard/chart-by-portfolios`, { params });
  }
}
