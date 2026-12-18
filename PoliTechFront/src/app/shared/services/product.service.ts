import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, of, throwError } from 'rxjs';
import { catchError, delay, tap } from 'rxjs/operators';
import { AuthService } from './auth.service';
import { ProductList } from './products.service';
import type { Rule } from './api/rules.service';

export interface Product {
  id?: number;
  lob: string;
  code: string;
  name: string;
  /** Optimistic lock ({@code pt_product_versions.lock_version}); also returned as ETag. */
  lockVersion?: number | null;
  /** pt_insurance_company.id; опционально */
  insCompanyId?: number | null;
  versionNo: number;
  versionStatus?: string;
  phType?: string;
  ioType?: string;
  waitingPeriod: {
    validatorType?: 'RANGE' | 'LIST' | 'NEXT_MONTH';
    validatorValue?: string;
  };
  policyTerm: {
    validatorType?: 'RANGE' | 'LIST' ;
    validatorValue?: string;
  };
  numberGenerator: {
    mask: string;
    maxValue: number;
    resetPolicy: 'YEARLY' | 'MONTHLY';
    xorMask: string;
  };
  quoteValidator: QuoteValidator[];
  saveValidator: QuoteValidator[];
  packages: Package[];
  vars: PolicyVar[];
  rules: Record<string, unknown>;
  /** CEL rules from pt_rules (product / LOB / tenant scope); populated on load only */
  celRules?: Rule[];
  /** Optional LK form page id (pt_policy_forms.page_id) */
  policyFormPageId?: string | null;
  /** Allowed payment methods (refdict paymentType / PaymentMethod); multi-select */
  paymentTypeCode?: string[];
  /** Allowed installment types (refdict installmentType); multi-select */
  installmentTypeCode?: string[];
  /** Allowed contract currencies (refdict contractCurrencyCode); multi-select */
  contractCurrencyCode?: string[];
  /** Allowed payment currencies (refdict currencyCode); multi-select */
  paymentCurrencyCode?: string[];
  /** Allowed insured-object currencies (refdict currencyCode); multi-select */
  insuredObjectCurrencyCodes?: string[];
}

export interface ProductDocumentation {
  productId: number;
  versionNo: number;
  markdown: string;
}

export interface PolicyVar {
  /** С бэкенда (схема / PvVar); для дерева на экране продукта */
  id?: number;
  parent_id?: number | null;
  varList?: string;
  format?: string;
  example?: string;
  isSystem?: boolean;
  isDeleted?: boolean;
  name?: string;
  varPath: string;
  varName: string;
  varCode: string;
  varDataType: string;
  varValue: string;
  varType: string;
  varCdm: string;
  varNr: number;
  varRefCode?: string;
  isTarifFactor?: boolean;
  isOptional?: boolean;
}

export interface QuoteValidator {
  lineNr?: number;
  keyLeft: string;
  ruleType: string;
  keyRight?: string;
  valueRight?: string;
  isKeyRightCustomValue?: boolean;
  dataType: string;
  errorText: string;
  /** С бэкенда: системные правила нельзя менять/удалять через API */
  isUpdatable?: boolean;
  /** QUOTE | SAVE — задаётся при вызове API */
  validatorType?: string;
}

export interface PackageFile {
  fileCode: string;
  fileName: string;
  fileId?: number;
  /** Порядковый номер части ПФ (merge). */
  fileNr?: number;
  /** FORM | STATIC | IOLIST1 | IOLIST2 */
  fileRenderType?: string;
  width?: number | null;
  coor_x?: number | null;
  coor_y?: number | null;
  /** NONE | LAST | FIRST | ALL */
  page?: string;
}

export interface Package {
  id?: number;
  code: string;
  name: string;
  covers: Cover[];
  files: PackageFile[];
  calculatorId?: number | null;
}

export interface Cover {
  code: string;
  isMandatory: boolean;
  waitingPeriod: string;
  coverageTerm: string;
  /** NONE | CALCULATED */
  sumInsuredMode?: string;
  /** NONE | CALCULATED */
  premiumMode?: string;
  /** NONE | OPTIONAL | MANDATORY */
  deductibleMode?: string;
  deductibles: Deductible[];
}

export interface Deductible {
  id: number;
  text: string;
}

/** Пакет: продукт, калькуляторы с тарифными таблицами и тестовые примеры. */
export interface ProductBundle {
  product: Product;
  calculators?: unknown[];
  examples?: {
    quote?: unknown;
    policy?: unknown;
  };
}

export interface UiProductData {
  jsonExample: string;
  lists: { [key: string]: { [key: string]: string } };
}

@Injectable({
  providedIn: 'root'
})
export class ProductService {
  constructor(
    private http: HttpClient,
    private authService: AuthService,
  ) {};

  private mockData: Product = {
    id: -1,
    lob: 'NS',
    code: 'NS_SPORT',
    name: 'НС спорт',
    versionNo: 1,
    waitingPeriod: {
      validatorType: undefined,
      validatorValue: undefined
    },
    policyTerm: {
      validatorType: undefined,
      validatorValue: undefined
    },
    numberGenerator: {
      mask: '',
      maxValue: 0,
      resetPolicy: 'MONTHLY',
      xorMask: ''
    },
    quoteValidator: [],
    saveValidator: [],
    packages: [],
    vars: [],
    rules: {}
  };

  // GET - Get product by ID
  fixProduct() {
    if (this.mockData) {
      if (!this.mockData.waitingPeriod || typeof this.mockData.waitingPeriod !== 'object') {
        this.mockData.waitingPeriod = { validatorType: 'RANGE', validatorValue: '' };
      }
      if (!this.mockData.policyTerm || typeof this.mockData.policyTerm !== 'object') {
        this.mockData.policyTerm = { validatorType: 'RANGE', validatorValue: '' };
      }
      if (!this.mockData.numberGenerator || typeof this.mockData.numberGenerator !== 'object') {
        this.mockData.numberGenerator = { mask: '', maxValue: 0, resetPolicy: 'MONTHLY', xorMask: '' };
      }
      if (!Array.isArray(this.mockData.quoteValidator)) {
        this.mockData.quoteValidator = [];
      }
      if (!Array.isArray(this.mockData.saveValidator)) {
        this.mockData.saveValidator = [];
      }
      if (!Array.isArray(this.mockData.packages)) {
        this.mockData.packages = [];
      }
      if (!this.mockData.rules || typeof this.mockData.rules !== 'object') {
        this.mockData.rules = {};
      }
    }
  }


  getProduct(id: number, versionNo: number): Observable<Product> {
    let baseUrl = this.authService.baseApiUrl + '/admin/products/' + id + '/versions/' + versionNo;

    return this.http.get<Product>(baseUrl).pipe(
      tap((data) => {
        this.applyProduct(data);
      }),
    );
  }

  getProductsList(): Observable<ProductList[]> {
    return this.http.get<ProductList[]>(`${this.authService.baseApiUrl}/admin/products`).pipe(
      catchError(error => {
        console.error('Error fetching products:', error);
        return of([]);
      })
    );
  }

  // POST - Create new product
  createProduct(product: Product): Observable<Product> {


    if (this.http) {
      return this.http.post<Product>(`${this.authService.baseApiUrl}/admin/products`, product).pipe(
        tap(createdProduct => {
          this.mockData = { ...createdProduct };
          this.fixProduct();
        }),
        catchError(error => {
          this.handleHttpError(error);
          return throwError(() => error);
        })
      );
    }
    this.mockData = product;
    return of({ ...product }).pipe(delay(500));
  }

  publishToProd(
    id: number,
    versionNo: number,
    lockVersion?: number | null,
    ignoreReview = false,
  ): Observable<Product> {
    const review = ignoreReview ? '?ignoreReview=true' : '';
    return this.http
      .post<Product>(
        `${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}/cmd/publish${review}`,
        {},
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((publishedProduct) => this.applyProduct(publishedProduct)));
  }

  createVersion(id: number, versionNo: number): Observable<Product> {
    return this.http.post<Product>(`${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}/cmd/create`, {}).pipe(
      tap((createdProduct) => this.applyProduct(createdProduct)),
    );
  }

  // PUT - Update existing product
  updateProduct(id: number, product: Product): Observable<Product> {
    const versionNo = product.versionNo;
    if (this.http) {
      return this.http
        .put<Product>(
          `${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}`,
          product,
          this.ifMatchOptions(product.lockVersion),
        )
        .pipe(
          tap((updatedProduct) => this.applyProduct(updatedProduct)),
          catchError((error) => {
            console.error('Error updating product:', error);
            return throwError(() => error);
          }),
        );
    }
    this.mockData = { ...product, id };
    return of({ ...this.mockData }).pipe(delay(500));
  }

  addPackage(
    productId: number,
    versionNo: number,
    pkg: Package,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .post<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages`,
        pkg,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  updatePackage(
    productId: number,
    versionNo: number,
    packageCode: string,
    pkg: Package,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .put<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages/${encodeURIComponent(packageCode)}`,
        pkg,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  deletePackage(
    productId: number,
    versionNo: number,
    packageCode: string,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .delete<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages/${encodeURIComponent(packageCode)}`,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  addCover(
    productId: number,
    versionNo: number,
    packageCode: string,
    cover: Cover,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .post<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages/${encodeURIComponent(packageCode)}/covers`,
        cover,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  updateCover(
    productId: number,
    versionNo: number,
    packageCode: string,
    coverCode: string,
    cover: Cover,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .put<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages/${encodeURIComponent(packageCode)}/covers/${encodeURIComponent(coverCode)}`,
        cover,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  deleteCover(
    productId: number,
    versionNo: number,
    packageCode: string,
    coverCode: string,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .delete<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/packages/${encodeURIComponent(packageCode)}/covers/${encodeURIComponent(coverCode)}`,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  updateVar(
    productId: number,
    versionNo: number,
    varCode: string,
    variable: PolicyVar,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .put<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/vars/${encodeURIComponent(varCode)}`,
        variable,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  deleteVar(
    productId: number,
    versionNo: number,
    varCode: string,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .delete<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/vars/${encodeURIComponent(varCode)}`,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  addValidator(
    productId: number,
    versionNo: number,
    rule: QuoteValidator,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .post<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/validators`,
        rule,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  updateValidator(
    productId: number,
    versionNo: number,
    rule: QuoteValidator,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .put<Product>(
        `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/validators`,
        rule,
        this.ifMatchOptions(lockVersion),
      )
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  deleteValidator(
    productId: number,
    versionNo: number,
    rule: QuoteValidator,
    lockVersion?: number | null,
  ): Observable<Product> {
    return this.http
      .delete<Product>(`${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/validators`, {
        body: rule,
        ...this.ifMatchOptions(lockVersion),
      })
      .pipe(tap((updatedProduct) => this.applyProduct(updatedProduct)));
  }

  /** Apply server product (incl. new lockVersion) onto in-memory document. */
  private applyProduct(updatedProduct: Product): void {
    this.mockData = { ...updatedProduct };
    this.fixProduct();
  }

  /**
   * Current optimistic lock of the loaded product version (from last GET/mutation).
   * Prefer passing explicit lockVersion into mutators when the UI holds {@link Product}.
   */
  get currentLockVersion(): number {
    return this.mockData?.lockVersion ?? 0;
  }

  private ifMatchOptions(lockVersion?: number | null): { headers: HttpHeaders } {
    const v = lockVersion ?? this.mockData?.lockVersion;
    if (v == null) {
      console.warn('Product If-Match: lockVersion is missing; sending "0"');
    }
    return { headers: new HttpHeaders({ 'If-Match': `"${v ?? 0}"` }) };
  }

  // DELETE - Delete product
  deleteProduct(id: number): Observable<void> {
    if (this.http) {
      return this.http.delete<void>(`${this.authService.baseApiUrl}/admin/products/${id}`).pipe(
        catchError((error) => {
          this.handleHttpError(error);
          return throwError(() => error);
        }),
      );
    }
    return of(void 0).pipe(delay(500));
  }

  // DELETE - Delete product version
  deleteProductVersion(id: number, versionNo: number, lockVersion?: number | null): Observable<void> {
    if (this.http) {
      return this.http.delete<void>(
        `${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}`,
        this.ifMatchOptions(lockVersion),
      ).pipe(
        catchError(error => {
          this.handleHttpError(error);
          return throwError(() => error);
        })
      );
    }
    return of(void 0).pipe(delay(500));
  }

  // Mock data for dropdowns
  getLobOptions(): Observable<string[]> {
    return of(['NS', 'OSAGO', 'KASKO', 'PROPERTY']).pipe(delay(200));
  }

  getKeyLeftOptions(): Observable<string[]> {
    return of(['insAmount', 'policyTerm', 'waitingPeriod', 'coverageCode', 'deductible']).pipe(delay(200));
  }

  getRuleTypeOptions(): Observable<string[]> {
    return of(['NOT_NULL','RANGE', '=', '!=', '>', '<', 'IN_LIST']).pipe(delay(200));
  }

  getCoverCodeOptions(): Observable<string[]> {
    return of(['PD', 'TPL', 'COMPREHENSIVE', 'THEFT', 'FIRE']).pipe(delay(200));
  }

  getDeductibleTypeOptions(): Observable<string[]> {
    return of(['OPTIONAL', 'MANDATORY']).pipe(delay(200));
  }

  getDeductibleUnitOptions(): Observable<string[]> {
    return of(['PERCENT', 'DAY', 'RUB']).pipe(delay(200));
  }

  getDeductibleSpecificOptions(): Observable<string[]> {
    return of(['EVERY', 'FROM_SECOND']).pipe(delay(200));
  }

  getValidatorTypeOptions(): Observable<string[]> {
    return of(['RANGE', 'LIST', 'NEXT_MONTH']).pipe(delay(200));
  }

  getResetPolicyOptions(): Observable<string[]> {
    return of(['YEARLY', 'MONTHLY']).pipe(delay(200));
  }

handleHttpError(error: any): string {
  if (!error || !error.status) {
    return 'Неизвестная ошибка';
  }
  switch (error.status) {
    case 0:
      return 'Нет соединения с сервером';
    case 400:
      return error.error?.message || 'Некорректный запрос (400)';
    case 401:
      return 'Неавторизован (401)';
    case 403:
      return 'Доступ запрещен (403)';
    case 404:
      return 'Ресурс не найден (404)';
    case 409:
      return 'Конфликт данных (409)';
    case 500:
      return 'Внутренняя ошибка сервера (500)';
    case 503:
      return 'Сервис недоступен (503)';
    default:
      return `Ошибка: ${error.status}`;
  }
}

  getTestRequestQuote(productId: number, versionNo: number): Observable<string> {
    const url = `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/example_quote`;
    return this.http.get(url, { responseType: 'text' });
  }

  getDocumentation(productId: number, versionNo: number): Observable<ProductDocumentation> {
    const url = `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/documentation`;
    return this.http.get<ProductDocumentation>(url);
  }

  getTestRequestSave(productId: number, versionNo: number): Observable<string> {
    const url = `${this.authService.baseApiUrl}/admin/products/${productId}/versions/${versionNo}/example_save`;
    return this.http.get(url, { responseType: 'text' })
  }

  getUiProductData(productId: number): Observable<UiProductData> {
    const url = `${this.authService.baseApiUrl}/admin/products/${productId}/forms`;
    return this.http.get<UiProductData>(url);
  }

  exportBundle(id: number, versionNo: number): Observable<ProductBundle> {
    const url = `${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}/bundle`;
    return this.http.get<ProductBundle>(url);
  }

  importBundle(bundle: ProductBundle): Observable<Product> {
    return this.http.post<Product>(`${this.authService.baseApiUrl}/admin/products/bundle`, bundle).pipe(
      tap((created) => this.applyProduct(created)),
      catchError((error) => {
        this.handleHttpError(error);
        return throwError(() => error);
      }),
    );
  }

  replaceBundle(id: number, versionNo: number, bundle: ProductBundle, lockVersion?: number | null): Observable<Product> {
    return this.http.put<Product>(
      `${this.authService.baseApiUrl}/admin/products/${id}/versions/${versionNo}/bundle`,
      bundle,
      this.ifMatchOptions(lockVersion),
    ).pipe(
      tap((updated) => this.applyProduct(updated)),
      catchError((error) => {
        this.handleHttpError(error);
        return throwError(() => error);
      }),
    );
  }
}
