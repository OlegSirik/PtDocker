import { Component, DestroyRef, OnDestroy, OnInit, inject, Inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CommonModule } from '@angular/common';

import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { MatTableModule } from '@angular/material/table';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatDialog, MatDialogModule, MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { ProductsService, ProductList } from '../../shared/services/products.service';
import { MatSelectModule } from '@angular/material/select';
import { ProductService, Product, ProductBundle, BusinessLineService } from '../../shared';
import { Observable, Subscription } from 'rxjs';
import {AsyncPipe} from '@angular/common';
import { AuthService } from '../../shared/services/auth.service';
import { InsCompanyService, InsuranceCompanyDto } from '../../shared/services/api/ins-company.service';

@Component({
    selector: 'app-products',
    imports: [
    CommonModule,
    FormsModule,
    MatCardModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatIconModule,
    MatTableModule,
    MatSnackBarModule,
    MatDialogModule,
    MatPaginatorModule
],
    templateUrl: './products.component.html',
    styleUrls: ['./products.component.scss']
})
export class ProductsComponent implements OnInit {
  private router = inject(Router);
  private route = inject(ActivatedRoute);
  private destroyRef = inject(DestroyRef);
  private svc = inject(ProductsService);
  private snack = inject(MatSnackBar);
  private dialog = inject(MatDialog);
  private authService = inject(AuthService);
  private insCompanyService = inject(InsCompanyService);
  private productService = inject(ProductService);


  products: ProductList[] = [];
  displayedColumns: string[] = ['id', 'lob', 'code', 'name', 'prodVersionNo', 'devVersionNo', 'actions'];
  searchText = '';
  pageSize = 25;
  pageIndex = 0;

  /** Страховые компании */
  insCompanies: InsuranceCompanyDto[] = [];
  insCompaniesDisplayedColumns: string[] = ['id', 'name', 'status', 'actions'];
  loadingInsCompanies = false;

  /** Выбранная СК из query ?insComp= — фильтр списка продуктов */
  selectedInsCompId: number | null = null;

  get filteredProducts(): ProductList[] {
    const s = this.searchText.trim().toLowerCase();
    if (!s) return this.products;
    return this.products.filter(p =>
      p.name.toLowerCase().includes(s) ||
      p.code.toLowerCase().includes(s) ||
      p.lob.toLowerCase().includes(s)
    );
  }

  get paginatedProducts(): ProductList[] {
    const startIndex = this.pageIndex * this.pageSize;
    return this.filteredProducts.slice(startIndex, startIndex + this.pageSize);
  }

  ngOnInit(): void {
    this.route.queryParamMap
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((params) => {
        const raw = params.get('insComp');
        if (raw == null || raw === '') {
          this.selectedInsCompId = null;
        } else {
          const n = Number(raw);
          this.selectedInsCompId = Number.isFinite(n) ? n : null;
        }
        this.loadProducts();
      });
    this.loadInsuranceCompanies();
  }

  loadProducts(): void {
    this.svc.getProducts(this.selectedInsCompId).subscribe((products) => {
      this.products = products;
    });
  }

  createWithAgent(): void {
    this.dialog.getDialogById('agent-product-dialog')?.close();
    const dialogRef = this.dialog.open(AgentProductDialogComponent, {
      id: 'agent-product-dialog',
      width: '640px',
      data: { sessionKey: Date.now() }
    });

    dialogRef.afterClosed().subscribe((created: { productId?: number; versionNo?: number } | undefined) => {
      if (created?.productId != null) {
        const versionNo = created.versionNo ?? 1;
        this.router.navigate(['/', this.authService.tenant, 'product', created.productId, 'version', versionNo]);
      } else {
        this.loadProducts();
      }
    });
  }

  createNewProduct(): void {
    const dialogRef = this.dialog.open(CreateProductDialogComponent, {
      width: '500px'
    });

    dialogRef.afterClosed().subscribe((createdProduct: import('../../shared/services/product.service').Product | undefined) => {
      if (createdProduct && createdProduct.id !== undefined) {
        const versionNo = createdProduct.versionNo ?? 0;
        this.router.navigate(['/', this.authService.tenant, 'product', createdProduct.id, 'version', versionNo]);
      }
    });
  }

  loadProductFromFile(): void {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.json,application/json,text/plain';
    input.onchange = (event: Event) => {
      const file = (event.target as HTMLInputElement)?.files?.[0];
      if (!file) {
        return;
      }

      const reader = new FileReader();
      reader.onload = () => {
        try {
          const payload = JSON.parse(String(reader.result ?? '{}')) as Product & Partial<ProductBundle>;
          if (Array.isArray(payload.calculators) && payload.product) {
            this.productService.importBundle(payload as ProductBundle).subscribe({
              next: (created) => {
                if (created?.id == null) {
                  this.snack.open('Ответ API не содержит id продукта', 'OK', { duration: 3000 });
                  return;
                }
                const versionNo = created.versionNo ?? 0;
                this.snack.open('Продукт загружен из файла', 'OK', { duration: 2000 });
                this.router.navigate(['/', this.authService.tenant, 'product', created.id, 'version', versionNo]);
              },
              error: (error) => {
                const message = this.productService.handleHttpError(error);
                this.snack.open(message || 'Ошибка загрузки из файла', 'OK', { duration: 4000 });
              },
            });
            return;
          }
          this.productService.createProduct(payload).subscribe({
            next: (created) => {
              if (created?.id == null) {
                this.snack.open('Ответ API не содержит id продукта', 'OK', { duration: 3000 });
                return;
              }
              const versionNo = created.versionNo ?? 0;
              this.snack.open('Продукт загружен из файла', 'OK', { duration: 2000 });
              this.router.navigate(['/', this.authService.tenant, 'product', created.id, 'version', versionNo]);
            },
            error: (error) => {
              const message = this.productService.handleHttpError(error);
              this.snack.open(message || 'Ошибка загрузки из файла', 'OK', { duration: 4000 });
            },
          });
        } catch {
          this.snack.open('Файл содержит некорректный JSON', 'OK', { duration: 4000 });
        }
      };
      reader.onerror = () => {
        this.snack.open('Не удалось прочитать файл', 'OK', { duration: 4000 });
      };
      reader.readAsText(file);
    };
    input.click();
  }

  editProduct(product: ProductList, event?: Event): void {
    event?.stopPropagation();
    if (!product?.id) return;

    // Use devVersionNo if available, otherwise use prodVersionNo, fallback to 0
    const versionNo = product.devVersionNo !== null ? product.devVersionNo :
                     product.prodVersionNo !== null ? product.prodVersionNo : 0;

    this.router.navigate(['/', this.authService.tenant, 'product', product.id, 'version', versionNo]);
  }

  deleteProduct(product: ProductList, event?: Event): void {
    event?.stopPropagation();
    const dialogRef = this.dialog.open(ConfirmDialogComponent, {
      width: '400px',
      data: { message: `Удалить продукт "${product.name}"?` }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result && product.id) {
        this.svc.deleteProduct(product.id).subscribe({
          next: () => {
            this.loadProducts();
            this.snack.open('Продукт удален', 'OK', { duration: 2000 });
          },
          error: () => {
            this.snack.open('Ошибка при удалении', 'OK', { duration: 2000 });
          }
        });
      }
    });
  }

  onSearch(searchValue: string): void {
    this.searchText = searchValue;
    this.pageIndex = 0; // Reset to first page when searching
  }

  onPageChange(event: PageEvent): void {
    this.pageIndex = event.pageIndex;
    this.pageSize = event.pageSize;
  }

  loadInsuranceCompanies(): void {
    this.loadingInsCompanies = true;
    this.insCompanyService.list().subscribe({
      next: (list) => {
        this.insCompanies = list;
        this.loadingInsCompanies = false;
      },
      error: () => {
        this.loadingInsCompanies = false;
        this.snack.open('Не удалось загрузить страховые компании', 'OK', { duration: 3000 });
      },
    });
  }

  addInsuranceCompany(): void {
    this.router.navigate(['/', this.authService.tenant, 'admin', 'ins-company', 'edit']);
  }

  editInsuranceCompany(row: InsuranceCompanyDto, event?: Event): void {
    event?.stopPropagation();
    if (row.id == null) return;
    this.router.navigate(['/', this.authService.tenant, 'admin', 'ins-company', String(row.id)]);
  }

  /** Клик по строке СК: переключить фильтр продуктов (?insComp=id); повторный клик по той же — сброс. */
  onInsuranceCompanyRowClick(row: InsuranceCompanyDto): void {
    if (row.id == null) return;
    const id = Number(row.id);
    const next =
      this.selectedInsCompId != null && this.selectedInsCompId === id ? null : id;
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { insComp: next },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  clearInsCompFilter(): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { insComp: null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  selectedInsCompanyName(): string | null {
    if (this.selectedInsCompId == null) return null;
    const c = this.insCompanies.find((x) => x.id != null && Number(x.id) === this.selectedInsCompId);
    return c?.name ?? null;
  }

  deleteInsuranceCompany(row: InsuranceCompanyDto, event?: Event): void {
    event?.stopPropagation();
    if (row.id == null) return;
    const dialogRef = this.dialog.open(ConfirmDialogComponent, {
      width: '400px',
      data: { message: `Удалить страховую компанию «${row.name}»?` },
    });
    dialogRef.afterClosed().subscribe((result) => {
      if (result) {
        this.insCompanyService.delete(row.id!).subscribe({
          next: () => {
            this.loadInsuranceCompanies();
            this.snack.open('Удалено', 'OK', { duration: 2000 });
          },
          error: () => {
            this.snack.open('Ошибка при удалении', 'OK', { duration: 2500 });
          },
        });
      }
    });
  }

  getInsStatusClass(status: string | undefined): string {
    const s = (status ?? '').toLowerCase();
    if (s === 'suspended') return 'pt-status-suspended';
    return 'pt-status-active';
  }
}

// Confirm Dialog Component
@Component({
    selector: 'app-confirm-dialog',
    imports: [MatDialogModule, MatButtonModule],
    template: `
    <h2 mat-dialog-title>Подтверждение</h2>
    <mat-dialog-content>{{ data.message }}</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close>Отмена</button>
      <button mat-flat-button color="warn" [mat-dialog-close]="true">Удалить</button>
    </mat-dialog-actions>
  `
})
export class ConfirmDialogComponent {
  constructor(@Inject(MAT_DIALOG_DATA) public data: { message: string }) {}
}

// Create Product Dialog Component

@Component({
    selector: 'app-create-product-dialog',
  imports: [
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatSelectModule,
    AsyncPipe
  ],
    template: `
    <h2 mat-dialog-title>Новый продукт</h2>
    <mat-dialog-content>
      <div>
        <mat-form-field appearance="outline" style="width: 100%; margin-bottom: 12px;">
          <mat-label>Линия бизнеса (lob)</mat-label>
          <mat-select [(ngModel)]="product.lob">
            @for (c of lobCodes$ | async; track c) {
              <mat-option [value]="c">{{ c }}</mat-option>
            }
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline" style="width: 100%; margin-bottom: 12px;">
          <mat-label>Код</mat-label>
          <input matInput [(ngModel)]="product.code" />
        </mat-form-field>

        <mat-form-field appearance="outline" style="width: 100%;">
          <mat-label>Название</mat-label>
          <input matInput [(ngModel)]="product.name" />
        </mat-form-field>
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button (click)="onCancel()">Отмена</button>
      <button mat-flat-button color="primary" [disabled]="!canCreate() || creating" (click)="onCreate()">
        Создать
      </button>
    </mat-dialog-actions>
    `
})
export class CreateProductDialogComponent {
  lobCodes$: Observable<string[]>;
  creating = false;
  product: Product = {
    lob: '',
    code: '',
    name: '',
    versionNo: 1,
    waitingPeriod: {},
    policyTerm: {},
    numberGenerator: { mask: '', maxValue: 0, resetPolicy: 'MONTHLY', xorMask: '' },
    quoteValidator: [],
    saveValidator: [],
    packages: [],
    vars: [],
    rules: {},
    contractCurrencyCode: ['RUB'],
    paymentCurrencyCode: ['RUB'],
    insuredObjectCurrencyCodes: ['RUB'],
  };

  constructor(
    private dialogRef: MatDialogRef<CreateProductDialogComponent>,
    private productService: ProductService,
    private businessLineService: BusinessLineService,
    private snackBar: MatSnackBar
  ) {
    this.lobCodes$ = this.businessLineService.getLobCodes();
  }

  canCreate(): boolean {
    return !!this.product.lob && !!this.product.code && !!this.product.name;
  }

  onCancel(): void {
    this.dialogRef.close();
  }

  onCreate(): void {
    if (!this.canCreate() || this.creating) return;
    this.creating = true;
    this.productService.createProduct(this.product).subscribe({
      next: (created: Product) => {
        this.creating = false;
        this.dialogRef.close(created);
      },
      error: (err) => {
        this.creating = false;
        const msg = this.productService.handleHttpError(err);
        this.snackBar.open(msg, 'OK', { duration: 2500 });
      }
    });
  }
}

@Component({
    selector: 'app-agent-product-dialog',
    imports: [
      CommonModule,
      FormsModule,
      MatDialogModule,
      MatFormFieldModule,
      MatInputModule,
      MatButtonModule
    ],
    template: `
    <h2 mat-dialog-title>С агентом</h2>
    <mat-dialog-content>
      <div class="agent-history">
        @for (message of messages; track $index) {
          <div class="agent-message" [class.agent-message-user]="message.role === 'user'">
            <strong>{{ message.role === 'user' ? 'Вы' : 'Агент' }}:</strong>
            {{ message.content }}
          </div>
        }
      </div>
      <mat-form-field appearance="outline" style="width: 100%; margin-top: 12px;">
        <mat-label>Запрос</mat-label>
        <textarea matInput rows="4" [(ngModel)]="text" [disabled]="sending"
          placeholder="Опишите линию бизнеса, объект страхования, ограничения и тариф"></textarea>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button (click)="onClose()">Закрыть</button>
      <button mat-flat-button color="primary" [disabled]="!text.trim() || sending" (click)="onSend()">
        Отправить
      </button>
    </mat-dialog-actions>
    `,
    styles: [`
      .agent-history { max-height: 240px; overflow: auto; display: flex; flex-direction: column; gap: 8px; }
      .agent-message { padding: 8px; background: #f5f5f5; border-radius: 6px; white-space: pre-wrap; }
      .agent-message-user { background: #e8f0fe; }
    `]
})
export class AgentProductDialogComponent implements OnInit, OnDestroy {
  text = '';
  sending = false;
  messages: { role: string; content: string }[] = [];
  productId?: number;
  versionNo?: number;
  private requestSub?: Subscription;

  constructor(
    private dialogRef: MatDialogRef<AgentProductDialogComponent>,
    private productsService: ProductsService,
    private snackBar: MatSnackBar
  ) {}

  ngOnInit(): void {
    this.resetSession();
  }

  ngOnDestroy(): void {
    this.requestSub?.unsubscribe();
    this.resetSession();
  }

  onClose(): void {
    const created = this.productId != null ? { productId: this.productId, versionNo: this.versionNo } : undefined;
    this.requestSub?.unsubscribe();
    this.resetSession();
    this.dialogRef.close(created);
  }

  onSend(): void {
    const prompt = this.text.trim();
    if (!prompt || this.sending) {
      return;
    }
    this.sending = true;
    this.requestSub?.unsubscribe();
    this.requestSub = this.productsService.agentChat({
      messages: this.messages,
      text: prompt,
      productId: this.productId ?? undefined,
      versionNo: this.versionNo ?? undefined
    }).subscribe({
      next: (response) => {
        this.sending = false;
        this.messages = response.messages ?? [...this.messages, { role: 'user', content: prompt }, { role: 'assistant', content: response.reply }];
        this.text = '';
        if (response.productId != null) {
          this.productId = response.productId;
          this.versionNo = response.versionNo ?? 1;
        }
      },
      error: (err) => {
        this.sending = false;
        const message = err?.error?.message || 'Не удалось вызвать агента';
        this.snackBar.open(message, 'OK', { duration: 3000 });
      }
    });
  }

  private resetSession(): void {
    this.text = '';
    this.sending = false;
    this.messages = [];
    this.productId = undefined;
    this.versionNo = undefined;
  }
}
