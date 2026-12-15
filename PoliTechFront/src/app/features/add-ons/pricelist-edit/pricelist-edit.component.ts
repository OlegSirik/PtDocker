import { Component, OnInit, inject, Inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { MatSelectModule } from '@angular/material/select';
import { MatOptionModule } from '@angular/material/core';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTableModule } from '@angular/material/table';
import { MatTabsModule } from '@angular/material/tabs';
import { MatDialog, MatDialogModule, MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AuthService } from '../../../shared/services/auth.service';
import { AddonPricelistService, PricelistDto, AddonProductRef } from '../../../shared/services/api/addon-pricelist.service';
import { AddonProvidersService, ProviderDto } from '../../../shared/services/api/addon-providers.service';
import { ProductService } from '../../../shared/services/product.service';
import { ProductList } from '../../../shared/services/products.service';
import { Rule, RulesService } from '../../../shared/services/api/rules.service';
import { LlmAssistResponse, LlmRuleDraft, LlmService } from '../../../shared/services/api/llm.service';
import { resolveLlmErrorMessage } from '../../../shared/utils/llm-error.util';

@Component({
  selector: 'app-pricelist-edit',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatIconModule,
    MatSelectModule,
    MatOptionModule,
    MatSnackBarModule,
    MatTableModule,
    MatTabsModule,
    MatDialogModule
  ],
  templateUrl: './pricelist-edit.component.html',
  styleUrls: ['./pricelist-edit.component.scss']
})
export class PricelistEditComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private pricelistService = inject(AddonPricelistService);
  private providersService = inject(AddonProvidersService);
  private productService = inject(ProductService);
  private snack = inject(MatSnackBar);
  private authService = inject(AuthService);
  private dialog = inject(MatDialog);
  private rulesService = inject(RulesService);

  pricelist: PricelistDto = {
    providerId: 0,
    code: '',
    name: '',
    status: 'ACTIVE'
  };
  provider: ProviderDto | null = null;
  productsList: ProductList[] = [];
  isNewRecord = true;
  loading = false;
  loadingProducts = false;
  loadingProductList = false;
  optionRules: Rule[] = [];
  productColumns = ['productId', 'productName', 'preconditions', 'actions'];

  get addonProducts(): AddonProductRef[] {
    return this.pricelist.addonProducts || [];
  }

  get headerTitle(): string {
    const pName = this.pricelist.name || '';
    const provName = this.provider?.name || '';
    return [pName, provName].filter(Boolean).join(' / ') || 'Pricelist';
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    const spId = this.route.snapshot.queryParamMap.get('spId');

    if (id && id !== 'edit') {
      this.isNewRecord = false;
      this.loading = true;
      this.pricelistService.getPricelist(+id).subscribe({
        next: (pl) => {
          this.pricelist = { ...pl };
          this.loadProvider();
          this.loadProductsList();
          this.loadOptionRules();
          this.loading = false;
        },
        error: () => {
          this.snack.open('Ошибка при загрузке', 'OK', { duration: 2000 });
          this.loading = false;
          this.goBack();
        }
      });
    } else {
      if (spId) {
        this.pricelist.providerId = +spId;
        this.loadProvider();
      }
      this.loadProductsList();
    }
  }

  loadProvider(): void {
    if (!this.pricelist.providerId) return;
    this.providersService.getById(this.pricelist.providerId).subscribe({
      next: (p) => this.provider = p
    });
  }

  loadProductsList(): void {
    this.loadingProductList = true;
    this.productService.getProductsList().subscribe({
      next: (products) => {
        this.productsList = products || [];
        this.loadingProductList = false;
      },
      error: () => this.loadingProductList = false
    });
  }

  save(): void {
    if (!this.pricelist.name?.trim() || !this.pricelist.code?.trim()) {
      this.snack.open('Заполните название и код', 'OK', { duration: 2000 });
      return;
    }
    if (!this.pricelist.providerId) {
      this.snack.open('Выберите провайдера', 'OK', { duration: 2000 });
      return;
    }

    this.loading = true;
    if (this.isNewRecord) {
      this.pricelistService.createPricelist(this.pricelist).subscribe({
        next: (saved) => {
          this.snack.open('Сохранено', 'OK', { duration: 2000 });
          this.router.navigate(['/', this.authService.tenant, 'admin', 'addon', 'sp-list']);
        },
        error: () => {
          this.snack.open('Ошибка при создании', 'OK', { duration: 2000 });
          this.loading = false;
        }
      });
    } else {
      if (!this.pricelist.id) {
        this.snack.open('ID не найден', 'OK', { duration: 2000 });
        this.loading = false;
        return;
      }
      this.pricelistService.updatePricelist(this.pricelist.id, this.pricelist).subscribe({
        next: () => {
          this.snack.open('Сохранено', 'OK', { duration: 2000 });
          this.goBack();
        },
        error: () => {
          this.snack.open('Ошибка при сохранении', 'OK', { duration: 2000 });
          this.loading = false;
        }
      });
    }
  }

  goBack(): void {
    this.router.navigate(['/', this.authService.tenant, 'admin', 'addon', 'sp-list']);
  }

  openAddProductDialog(): void {
    const openWithProducts = (products: ProductList[]) => {
      const existingIds = new Set((this.pricelist.addonProducts || []).map(ap => ap.productId));
      const available = products.filter(p => p.id && !existingIds.has(p.id));

      const dialogRef = this.dialog.open(AddonProductDialogComponent, {
        width: '420px',
        data: { products: available, loading: false }
      });

      dialogRef.afterClosed().subscribe((productId: number | null) => {
        if (productId) {
          this.addProduct(productId);
        }
      });
    };

    if (this.productsList.length > 0) {
      openWithProducts(this.productsList);
    } else {
      this.productService.getProductsList().subscribe({
        next: (list) => {
          this.productsList = list || [];
          openWithProducts(this.productsList);
        }
      });
    }
  }

  addProduct(productId: number): void {
    const refs = [...(this.pricelist.addonProducts || []), { productId, preconditions: '' }];
    this.pricelist = { ...this.pricelist, addonProducts: refs };
    if (!this.isNewRecord && this.pricelist.id) {
      this.loadingProducts = true;
      this.pricelistService.updatePricelist(this.pricelist.id, this.pricelist).subscribe({
        next: (updated) => {
          this.pricelist = updated;
          this.loadingProducts = false;
          this.snack.open('Продукт добавлен', 'OK', { duration: 2000 });
        },
        error: () => {
          this.loadingProducts = false;
        }
      });
    }
  }

  removeProduct(productId: number): void {
    const rule = this.optionRules.find(item => item.code === this.optionRuleCode(productId));
    const unlink = () => this.unlinkProduct(productId);
    if (rule?.id) {
      this.rulesService.delete(rule.id).subscribe({
        next: () => {
          this.optionRules = this.optionRules.filter(item => item.id !== rule.id);
          unlink();
        },
        error: () => this.snack.open('Не удалось снять правило', 'OK', { duration: 2500 }),
      });
      return;
    }
    unlink();
  }

  private unlinkProduct(productId: number): void {
    const refs = (this.pricelist.addonProducts || []).filter(ap => ap.productId !== productId);
    this.pricelist = { ...this.pricelist, addonProducts: refs };
    if (!this.isNewRecord && this.pricelist.id) {
      this.loadingProducts = true;
      this.pricelistService.updatePricelist(this.pricelist.id, this.pricelist).subscribe({
        next: (updated) => {
          this.pricelist = updated;
          this.loadingProducts = false;
          this.snack.open('Продукт удалён', 'OK', { duration: 2000 });
        },
        error: () => {
          this.loadingProducts = false;
        }
      });
    }
  }

  getProductName(productId: number): string {
    const p = this.productsList.find(pl => pl.id === productId);
    return p ? (p.name || p.code || String(productId)) : String(productId);
  }

  loadOptionRules(): void {
    this.rulesService.list({
      ruleType: 'POLICY_OPTION',
      scopeType: 'PRODUCT',
      recordStatus: 'ACTIVE',
    }).subscribe({
      next: (rules) => this.optionRules = rules || [],
      error: () => this.optionRules = [],
    });
  }

  optionRuleCode(productId: number): string | null {
    const product = this.productsList.find(pl => pl.id === productId);
    if (!product?.code || !this.pricelist.code) {
      return null;
    }
    return `${this.pricelist.code}-${product.code}`;
  }

  hasOptionRule(productId: number): boolean {
    const code = this.optionRuleCode(productId);
    return !!code && this.optionRules.some(rule => rule.code === code);
  }

  openOptionRuleDialog(ap: AddonProductRef): void {
    const product = this.productsList.find(pl => pl.id === ap.productId);
    if (!product?.code || !product.id || !this.pricelist.code) {
      this.snack.open('У опции и страхового продукта должен быть код', 'OK', { duration: 2500 });
      return;
    }
    const code = `${this.pricelist.code}-${product.code}`;
    const existing = this.optionRules.find(rule => rule.code === code) ?? null;
    const dialogRef = this.dialog.open(AddonOptionRuleDialogComponent, {
      width: '640px',
      data: {
        optionName: this.pricelist.name || this.pricelist.code,
        optionCode: this.pricelist.code,
        productName: product.name || product.code,
        productCode: product.code,
        productId: product.id,
        versionNo: product.devVersionNo ?? product.prodVersionNo,
        rule: existing,
      },
    });
    dialogRef.afterClosed().subscribe((saved: boolean) => {
      if (saved) {
        this.loadOptionRules();
      }
    });
  }
}

@Component({
  selector: 'app-addon-product-dialog',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatSelectModule,
    MatOptionModule,
    MatButtonModule
  ],
  template: `
    <h2 mat-dialog-title>Добавить продукт</h2>
    <mat-dialog-content>
      <mat-form-field appearance="outline" style="width: 100%;">
        <mat-label>Продукт</mat-label>
        <mat-select [(ngModel)]="selectedProductId" [disabled]="loading">
          <mat-option *ngFor="let product of products" [value]="product.id">
            {{ product.name }} ({{ product.code }})
          </mat-option>
        </mat-select>
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close>Отмена</button>
      <button mat-flat-button color="primary" [disabled]="!selectedProductId" (click)="onSave()">
        Сохранить
      </button>
    </mat-dialog-actions>
  `
})
export class AddonProductDialogComponent {
  selectedProductId: number | null = null;

  constructor(
    @Inject(MAT_DIALOG_DATA)
    public data: { products: ProductList[]; loading: boolean },
    private dialogRef: MatDialogRef<AddonProductDialogComponent>
  ) {}

  get products(): ProductList[] {
    return this.data.products || [];
  }

  get loading(): boolean {
    return this.data.loading;
  }

  onSave(): void {
    if (!this.selectedProductId) return;
    this.dialogRef.close(this.selectedProductId);
  }
}

export interface AddonOptionRuleDialogData {
  optionName: string;
  optionCode: string;
  productName: string;
  productCode: string;
  productId: number;
  versionNo?: number;
  rule: Rule | null;
}

@Component({
  selector: 'app-addon-option-rule-dialog',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatSnackBarModule,
  ],
  template: `
    <h2 mat-dialog-title style="color: #495057; font-size: 18px; font-weight: 600;">
      Доступность доп продукта {{ data.optionName }} для {{ data.productName }}
    </h2>
    <div mat-dialog-content style="padding-top: 20px;">
      <mat-form-field appearance="outline" style="width: 100%; margin-bottom: 16px;">
        <mat-label>Текст для LLM</mat-label>
        <textarea matInput rows="3" [(ngModel)]="llmText"></textarea>
      </mat-form-field>
      <div style="margin-bottom: 16px;">
        <button mat-stroked-button type="button" [disabled]="askingLlm || !llmText.trim()" (click)="createRule()">
          Создать правило
        </button>
      </div>
      <mat-form-field appearance="outline" style="width: 100%; margin-bottom: 16px;">
        <mat-label>Текст правила на CEL</mat-label>
        <textarea matInput rows="4" [(ngModel)]="expression"></textarea>
      </mat-form-field>
    </div>
    <div mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Отмена</button>
      <button mat-raised-button color="primary" [disabled]="saving || !expression.trim()" (click)="save()">
        Сохранить
      </button>
    </div>
  `,
})
export class AddonOptionRuleDialogComponent {
  private llmService = inject(LlmService);
  private rulesService = inject(RulesService);
  private snack = inject(MatSnackBar);

  llmText = '';
  expression = '';
  askingLlm = false;
  saving = false;

  constructor(
    @Inject(MAT_DIALOG_DATA) public data: AddonOptionRuleDialogData,
    private dialogRef: MatDialogRef<AddonOptionRuleDialogComponent, boolean>,
  ) {
    this.llmText = data.rule?.llmText || '';
    this.expression = data.rule?.expression || '';
  }

  createRule(): void {
    const text = this.llmText.trim();
    if (!text) {
      return;
    }
    if (!this.data.versionNo) {
      this.snack.open('У страхового продукта нет версии для LLM', 'OK', { duration: 3500 });
      return;
    }
    this.askingLlm = true;
    this.llmService.assist(this.data.productId, this.data.versionNo, text, 'RULE').subscribe({
      next: (response) => this.applyLlmResponse(response),
      error: (err) => {
        this.askingLlm = false;
        this.snack.open(resolveLlmErrorMessage(err), 'OK', { duration: 5000 });
      },
    });
  }

  private applyLlmResponse(response: LlmAssistResponse): void {
    this.askingLlm = false;
    if (!response.success) {
      this.snack.open(response.errors?.join('; ') || 'LLM вернул ошибку', 'OK', { duration: 4000 });
      return;
    }
    const draft = response.result as LlmRuleDraft | undefined;
    if (!draft?.condition) {
      this.snack.open('В ответе нет CEL-выражения', 'OK', { duration: 3000 });
      return;
    }
    this.expression = draft.condition;
    this.snack.open('CEL-выражение подставлено', 'OK', { duration: 2000 });
  }

  save(): void {
    const expression = this.expression.trim();
    if (!expression) {
      return;
    }
    const payload: Rule = {
      code: `${this.data.optionCode}-${this.data.productCode}`,
      name: `Option:${this.data.optionName}`,
      scopeType: 'PRODUCT',
      scopeCode: this.data.productCode,
      ruleType: 'POLICY_OPTION',
      expression,
      llmText: this.llmText,
      message: 'Опция недоступна',
      recordStatus: 'ACTIVE',
      priority: this.data.rule?.priority ?? 100,
    };
    this.saving = true;
    const request = this.data.rule?.id
      ? this.rulesService.update(this.data.rule.id, payload)
      : this.rulesService.create(payload);
    request.subscribe({
      next: () => {
        this.saving = false;
        this.dialogRef.close(true);
      },
      error: () => {
        this.saving = false;
        this.snack.open('Ошибка сохранения правила', 'OK', { duration: 2500 });
      },
    });
  }
}
