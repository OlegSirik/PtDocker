import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { catchError, map, Observable, of, tap } from 'rxjs';
import { AuthService } from './auth.service';
import { BaseApiService } from './api/base-api.service';
import { EnvService } from './env.service';

export interface BusinessLineVar {
  varCode: string;
  varType: string;
  varPath: string;
  varName: string;
  varDataType: string;
  varValue: string;
  varNr: number;
  id?: number;
  parent_id?: number;
  varList?: string;
  format?: string;
  example?: string;
  isSystem?: boolean;
  isDeleted?: boolean;
  name?: string;
  /** См. {@link TreeTableSourceRow.unsavedSchemaRow} — дублируется в проекции дерева схемы. */
  unsavedSchemaRow?: 'new' | 'modified';
}

export interface BusinessLineCover {
  coverCode: string;
  coverName: string;
  risks: string;
}

export interface BusinessLineFile {
  fileCode: string;
  fileName: string;
}

export interface RefFileType {
  code: string;
  name: string;
}

export interface BusinessLineCoefficient {
  varCode: string;
  varName: string;
  altVarCode: string;
  altVarValue: string;
  errorTextIfNotFound?: string;
  /** SUM | MAX | MIN | AVG. Обязателен, если есть колонка ARRAY_STRING. */
  resultAggregate?: string;
  columns: BusinessLineCoefficientColumn[];
}

export interface BusinessLineCoefficientColumn {
  varCode: string;
  varDataType: string;
  nr: string;
  conditionOperator: string;
  sortOrder: string;
}

export interface BusinessLineSemantic {
  synonyms?: string[];
  examples?: string[];
  negativeExamples?: string[];
}

export interface BusinessLineEdit {
  id: number;
  mpCode: string;
  mpName: string;
  mpDescription?: string;
  mpSemantic?: BusinessLineSemantic;
  mpPhType: string;
  mpInsObjectType: string;
  /** Optimistic lock ({@code pt_lobs.lock_version}); also returned as ETag. */
  lockVersion?: number | null;
  mpVars: BusinessLineVar[];
  mpCovers: BusinessLineCover[];
  mpFiles?: BusinessLineFile[];
  mpCoefficients?: BusinessLineCoefficient[];
}

@Injectable({
  providedIn: 'root'
})
export class BusinessLineEditService extends BaseApiService<BusinessLineEdit> {

  constructor(http: HttpClient, env: EnvService, authService: AuthService) {
      super(http, env, 'admin/lobs', authService);
  }  

  listFileTypes(): Observable<RefFileType[]> {
    return this.http.get<RefFileType[]>(`${this.authService.baseApiUrl}/admin/ref-file-types`);
  }

  listFileRenderTypes(): Observable<RefFileType[]> {
    return this.http.get<RefFileType[]>(`${this.authService.baseApiUrl}/admin/ref-file-render-types`);
  }

  getBusinessLineByCode(code: String): Observable<BusinessLineEdit> {
    return this.http.get<BusinessLineEdit>(`${this.authService.baseApiUrl}/admin/lobs/${code}`);
  }

  saveBusinessLine(businessLine: BusinessLineEdit): Observable<BusinessLineEdit> {
    if (businessLine.id > 0) {
      return this.update(businessLine.id, businessLine, this.ifMatchHeaderMap(businessLine.lockVersion)).pipe(
        tap((saved) => {
          if (saved?.lockVersion != null) {
            businessLine.lockVersion = saved.lockVersion;
          }
        }),
      );
    }
    return this.create(businessLine).pipe(
      tap((saved) => {
        if (saved?.lockVersion != null) {
          businessLine.lockVersion = saved.lockVersion;
        }
      }),
    );
  }

  private ifMatchHeaderMap(lockVersion?: number | null): { [key: string]: string } {
    return { 'If-Match': `"${lockVersion ?? 0}"` };
  }

  private ifMatchHttpOptions(lockVersion?: number | null): { headers: HttpHeaders } {
    return { headers: new HttpHeaders(this.ifMatchHeaderMap(lockVersion)) };
  }

  getLobVars(lob: string): Observable<string[]> {
    return this.getBusinessLineByCode(lob).pipe(
      map((businessLine: BusinessLineEdit | null) => {
        if (businessLine && Array.isArray(businessLine.mpVars)) {
          return businessLine.mpVars.map((v: any) => v.varCode);
        }
        return [];
      }),
      catchError(() => of([]))
    );
  }

  getLobCovers(lob: string): Observable<string[]> {
    return this.getBusinessLineByCode(lob).pipe(
      map((businessLine: BusinessLineEdit | null) => {
        if (businessLine && Array.isArray(businessLine.mpCovers)) {
          return businessLine.mpCovers.map((c: any) => c.coverCode);
        }
        return [];
      }),
      catchError(() => of([]))
    );
  }

  getExampleJson(lobCode: string): Observable<any> {
   
    return this.http.get<any>(`${this.authService.baseApiUrl}/admin/lobs/${lobCode}/example`).pipe(
      catchError((error) => {
        console.error('Error fetching example JSON:', error);
        return of({
          policyHolder: {
            person: {
              firstName: 'John',
              lastName: 'Doe'
            }
          }
        });
      })
    );
  }

  listExtensionAttributes(lobId: number): Observable<BusinessLineVar[]> {
    return this.http.get<BusinessLineVar[]>(
      `${this.authService.baseApiUrl}/admin/lobs/${lobId}/attributes`,
    );
  }

  createExtensionAttribute(
    lobId: number,
    body: LobExtensionAttributeRequest,
    lockVersion?: number | null,
  ): Observable<BusinessLineVar> {
    return this.http.post<BusinessLineVar>(
      `${this.authService.baseApiUrl}/admin/lobs/${lobId}/attributes`,
      body,
      this.ifMatchHttpOptions(lockVersion),
    );
  }

  updateExtensionAttribute(
    lobId: number,
    attrId: number,
    body: LobExtensionAttributeRequest,
    lockVersion?: number | null,
  ): Observable<BusinessLineVar> {
    return this.http.put<BusinessLineVar>(
      `${this.authService.baseApiUrl}/admin/lobs/${lobId}/attributes/${attrId}`,
      body,
      this.ifMatchHttpOptions(lockVersion),
    );
  }

  deleteExtensionAttribute(
    lobId: number,
    attrId: number,
    lockVersion?: number | null,
  ): Observable<void> {
    return this.http.delete<void>(
      `${this.authService.baseApiUrl}/admin/lobs/${lobId}/attributes/${attrId}`,
      this.ifMatchHttpOptions(lockVersion),
    );
  }

}

/** parent: POLICY → pl_attr_*; INSOBJECT → io_attr_* */
export interface LobExtensionAttributeRequest {
  parent: 'POLICY' | 'INSOBJECT';
  code: string;
  varDataType: 'STRING' | 'NUMBER' | 'ARRAY_STRING';
  varName: string;
  varList?: string | null;
  format?: string | null;
  example?: string | null;
}