import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import {
  BusinessLine,
  InsuranceCompany,
  PolicyForm,
  Product,
  ProductListItem,
} from './models';

@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);

  companies(): Promise<InsuranceCompany[]> {
    return firstValueFrom(this.http.get<InsuranceCompany[]>('/bff/ins-companies'));
  }

  lobs(): Promise<BusinessLine[]> {
    return firstValueFrom(this.http.get<BusinessLine[]>('/bff/lobs'));
  }

  forms(): Promise<PolicyForm[]> {
    return firstValueFrom(this.http.get<PolicyForm[]>('/bff/policy-forms'));
  }

  products(insComp: number | null): Promise<ProductListItem[]> {
    let params = new HttpParams();
    if (insComp != null) {
      params = params.set('insComp', String(insComp));
    }
    return firstValueFrom(this.http.get<ProductListItem[]>('/bff/products', { params }));
  }

  product(id: number, versionNo: number): Promise<Product> {
    return firstValueFrom(this.http.get<Product>(`/bff/products/${id}/versions/${versionNo}`));
  }

  create(product: Product): Promise<Product> {
    return firstValueFrom(this.http.post<Product>('/bff/products', product));
  }

  save(product: Product): Promise<Product> {
    return firstValueFrom(
      this.http.put<Product>(`/bff/products/${product.id}/versions/${product.versionNo}`, product),
    );
  }

  remove(id: number): Promise<void> {
    return firstValueFrom(
      this.http.delete(`/bff/products/${id}`, { responseType: 'text' }),
    ).then(() => undefined);
  }

  removeVersion(id: number, versionNo: number): Promise<void> {
    return firstValueFrom(
      this.http.delete(`/bff/products/${id}/versions/${versionNo}`, { responseType: 'text' }),
    ).then(() => undefined);
  }

  publish(id: number, versionNo: number): Promise<Product> {
    return firstValueFrom(
      this.http.post<Product>(`/bff/products/${id}/versions/${versionNo}/cmd/publish`, {}),
    );
  }

  newVersion(id: number, versionNo: number): Promise<Product> {
    return firstValueFrom(
      this.http.post<Product>(`/bff/products/${id}/versions/${versionNo}/cmd/create`, {}),
    );
  }
}

export function apiError(error: unknown, fallback: string): string {
  if (error instanceof HttpErrorResponse) {
    const body = error.error;
    if (typeof body === 'string' && body.trim()) {
      try {
        const parsed = JSON.parse(body) as { message?: string };
        if (parsed.message) {
          return parsed.message;
        }
      } catch {
        return body;
      }
    }
    if (body && typeof body === 'object' && 'message' in body && body.message) {
      return String(body.message);
    }
    return error.message || fallback;
  }
  return fallback;
}
