import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import {
  Rule,
  RulesService,
  RuleScopeType,
  RuleType,
} from '../../../shared/services/api/rules.service';
import { LlmAssistResponse, LlmRuleDraft, LlmService } from '../../../shared/services/api/llm.service';
import { TenantLlmConfigService } from '../../../shared/services/api/tenant-llm-config.service';
import { resolveLlmErrorMessage } from '../../../shared/utils/llm-error.util';
import { ProductsService, ProductList } from '../../../shared/services/products.service';
import { AuthService } from '../../../shared/services/auth.service';
import { Observable, of } from 'rxjs';
import { catchError, map } from 'rxjs/operators';

@Component({
  selector: 'app-rule-edit',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatSnackBarModule,
  ],
  templateUrl: './rule-edit.component.html',
  styleUrls: ['./rule-edit.component.scss'],
})
export class RuleEditComponent implements OnInit {
  private rulesService = inject(RulesService);
  private llmService = inject(LlmService);
  private tenantLlmConfigService = inject(TenantLlmConfigService);
  private productsService = inject(ProductsService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private auth = inject(AuthService);
  private snack = inject(MatSnackBar);

  rule: Rule = {
    code: '',
    name: '',
    scopeType: 'PRODUCT',
    scopeCode: '',
    ruleType: 'PRE_QUOTE_VALIDATION',
    priority: 100,
    recordStatus: 'ACTIVE',
    expressionLanguage: 'CEL',
    expression: '',
    message: '',
    llmText: '',
  };

  isNew = true;
  saving = false;
  askingLlm = false;
  llmReady = true;
  scopeLocked = false;
  ruleTypeLocked = false;

  /** Set when opened from product page (scopeType=PRODUCT). */
  private contextProductId?: string;
  private contextVersionNo?: string;
  private contextReturnUrl?: string;
  private contextTab?: string;
  private contextRuleType?: RuleType;

  readonly ruleTypes: RuleType[] = [
    'PRE_QUOTE_VALIDATION',
    'POST_QUOTE_VALIDATION',
    'PRE_SAVE_VALIDATION',
//    'POST_SAVE_VALIDATION',
//    'QUOTE_CALCULATION',
    'UNDERWRITING',
//    'WORKFLOW',
//    'CROSS_SELL',
//    'FRAUD_CHECK',
//    'ISSUANCE',
//    'RENEWAL',
  ];
  readonly scopeTypes: RuleScopeType[] = ['PRODUCT', 'PACKAGE', 'LOB', 'TENANT', 'CLIENT'];

  ngOnInit(): void {
    this.loadLlmStatus();
    this.applyNavigationContext();

    const id = this.route.snapshot.paramMap.get('id');
    if (id && id !== 'edit') {
      this.isNew = false;
      this.rulesService.getById(id).subscribe({
        next: (rule) => {
          this.rule = { ...rule };
          if (this.scopeLocked) {
            this.rule.scopeType = this.route.snapshot.queryParamMap.get('scopeType') as RuleScopeType;
            this.rule.scopeCode = this.route.snapshot.queryParamMap.get('scopeCode') ?? '';
          }
          if (this.ruleTypeLocked && this.contextRuleType) {
            this.rule.ruleType = this.contextRuleType;
          }
        },
        error: () => this.snack.open('Правило не найдено', 'OK', { duration: 2500 }),
      });
    }
  }

  private applyNavigationContext(): void {
    const qp = this.route.snapshot.queryParamMap;
    const scopeType = qp.get('scopeType') as RuleScopeType | null;
    const scopeCode = qp.get('scopeCode')?.trim() ?? '';

    this.contextProductId = qp.get('productId') ?? undefined;
    this.contextVersionNo = qp.get('versionNo') ?? undefined;
    this.contextReturnUrl = qp.get('returnUrl') ?? undefined;
    this.contextTab = qp.get('tab') ?? undefined;

    if (scopeType && scopeCode) {
      this.scopeLocked = true;
      this.rule.scopeType = scopeType;
      this.rule.scopeCode = scopeCode;
    }

    const ruleType = qp.get('ruleType') as RuleType | null;
    if (ruleType && this.ruleTypes.includes(ruleType)) {
      this.ruleTypeLocked = true;
      this.contextRuleType = ruleType;
      this.rule.ruleType = ruleType;
    }
  }

  save(): void {
    this.saving = true;
    const done = () => {
      this.saving = false;
      this.back();
    };
    if (this.isNew) {
      this.rulesService.create(this.rule).subscribe({
        next: () => {
          this.snack.open('Правило создано', 'OK', { duration: 2000 });
          done();
        },
        error: () => {
          this.saving = false;
          this.snack.open('Ошибка сохранения', 'OK', { duration: 2500 });
        },
      });
    } else if (this.rule.id) {
      this.rulesService.update(this.rule.id, this.rule).subscribe({
        next: () => {
          this.snack.open('Правило обновлено', 'OK', { duration: 2000 });
          done();
        },
        error: () => {
          this.saving = false;
          this.snack.open('Ошибка сохранения', 'OK', { duration: 2500 });
        },
      });
    }
  }

  delete(): void {
    if (!this.rule.id || !confirm('Удалить правило?')) return;
    this.rulesService.delete(this.rule.id).subscribe({
      next: () => {
        this.snack.open('Правило удалено', 'OK', { duration: 2000 });
        this.back();
      },
      error: () => this.snack.open('Ошибка удаления', 'OK', { duration: 2500 }),
    });
  }

  private loadLlmStatus(): void {
    this.tenantLlmConfigService.getConfig().subscribe({
      next: (view) => {
        this.llmReady = view.configured && view.enabled;
      },
      error: () => {
        this.llmReady = false;
      },
    });
  }

  askLlm(): void {
    const text = (this.rule.llmText || '').trim();
    if (!text) {
      return;
    }

    if (this.rule.scopeType === 'TENANT' || this.rule.scopeType === 'CLIENT') {
      this.snack.open('LLM для scope TENANT и CLIENT пока не поддерживается', 'OK', { duration: 3500 });
      return;
    }

    if (!this.rule.scopeCode?.trim()) {
      this.snack.open('Укажите scope code', 'OK', { duration: 3500 });
      return;
    }

    this.askingLlm = true;
    const scopeCode = this.rule.scopeCode.trim();

    if (this.rule.scopeType === 'LOB') {
      this.llmService.assistLob(scopeCode, text, 'RULE').subscribe({
        next: (response) => this.applyLlmResponse(response),
        error: (err) => {
          this.askingLlm = false;
          this.snack.open(resolveLlmErrorMessage(err), 'OK', { duration: 5000 });
        },
      });
      return;
    }

    // PRODUCT: scopeCode = productCode; PACKAGE: productCode/packageCode
    const productCode =
      this.rule.scopeType === 'PACKAGE'
        ? this.productCodeFromPackageScope(scopeCode)
        : scopeCode;
    if (!productCode) {
      this.askingLlm = false;
      this.snack.open(
        'Для PACKAGE укажите scope code как productCode/packageCode',
        'OK',
        { duration: 4000 },
      );
      return;
    }

    this.resolveProductLlmContext(productCode).subscribe({
      next: (ctx) => {
        if (!ctx) {
          return;
        }
        this.llmService.assist(ctx.productId, ctx.versionNo, text, 'RULE').subscribe({
          next: (response) => this.applyLlmResponse(response),
          error: (err) => {
            this.askingLlm = false;
            this.snack.open(resolveLlmErrorMessage(err), 'OK', { duration: 5000 });
          },
        });
      },
      error: () => {
        this.askingLlm = false;
        this.snack.open('Не удалось подготовить контекст для LLM', 'OK', { duration: 3000 });
      },
    });
  }

  /** PACKAGE scopeCode = "{productCode}/{packageCode}" → productCode */
  private productCodeFromPackageScope(scopeCode: string): string | null {
    const slash = scopeCode.indexOf('/');
    if (slash <= 0 || slash === scopeCode.length - 1) {
      return null;
    }
    return scopeCode.slice(0, slash).trim() || null;
  }

  private resolveProductLlmContext(
    productCode: string,
  ): Observable<{ productId: number; versionNo: number } | null> {
    return this.productsService.getProducts().pipe(
      map((products) =>
        this.resolveProductContext(products, productCode, `Продукт не найден: ${productCode}`),
      ),
      catchError(() => {
        this.failLlmContext('Не удалось загрузить список продуктов');
        return of(null);
      }),
    );
  }

  private resolveProductContext(
    products: ProductList[],
    productCode: string,
    notFoundMessage: string,
  ): { productId: number; versionNo: number } | null {
    const product = products.find((p) => p.code === productCode);
    if (!product?.id) {
      this.failLlmContext(notFoundMessage);
      return null;
    }
    return this.pickProductVersion(product, 'У продукта нет версии для LLM');
  }

  private pickProductVersion(
    product: ProductList,
    noVersionMessage: string,
  ): { productId: number; versionNo: number } | null {
    const versionNo = product.devVersionNo ?? product.prodVersionNo;
    if (!product.id || !versionNo) {
      this.failLlmContext(noVersionMessage);
      return null;
    }
    return { productId: product.id, versionNo };
  }

  private failLlmContext(message: string): void {
    this.askingLlm = false;
    this.snack.open(message, 'OK', { duration: 3500 });
  }

  private applyLlmResponse(response: LlmAssistResponse): void {
    this.askingLlm = false;
    if (!response.success) {
      const msg = response.errors?.join('; ') || 'LLM вернул ошибку';
      this.snack.open(msg, 'OK', { duration: 4000 });
      return;
    }
    const draft = response.result as LlmRuleDraft | undefined;
    if (!draft?.condition) {
      this.snack.open('В ответе нет CEL-выражения', 'OK', { duration: 3000 });
      return;
    }
    this.rule.expression = draft.condition;
    if (this.isNew && draft.code && !this.rule.code) {
      this.rule.code = draft.code;
    }
    if (draft.name && !this.rule.name) {
      this.rule.name = draft.name;
    }
    if (draft.message) {
      this.rule.message = draft.message;
    }
    if (response.warnings?.length) {
      this.snack.open(response.warnings.join('; '), 'OK', { duration: 5000 });
    } else {
      this.snack.open('CEL-выражение подставлено', 'OK', { duration: 2000 });
    }
  }

  back(): void {
    const tenantCode = this.route.snapshot.params['tenantId'] || this.auth.tenant || '';
    const qp = this.route.snapshot.queryParamMap;
    const contextScopeType = (qp.get('scopeType') as RuleScopeType | null) ?? this.rule.scopeType;

    if (this.contextReturnUrl) {
      this.router.navigateByUrl(this.contextReturnUrl);
      return;
    }

    if (
      (contextScopeType === 'PRODUCT' || contextScopeType === 'PACKAGE') &&
      this.contextProductId
    ) {
      const queryParams: Record<string, string> = {};
      if (this.contextTab) {
        queryParams['tab'] = this.contextTab;
      }
      if (this.contextVersionNo) {
        this.router.navigate(
          ['/', tenantCode, 'product', this.contextProductId, 'version', this.contextVersionNo],
          { queryParams },
        );
      } else {
        this.router.navigate(['/', tenantCode, 'product', this.contextProductId], { queryParams });
      }
      return;
    }

    if (contextScopeType === 'LOB') {
      const lobCode = qp.get('lobCode')?.trim() || this.rule.scopeCode?.trim();
      if (lobCode) {
        const queryParams: Record<string, string> = {};
        if (this.contextTab) {
          queryParams['tab'] = this.contextTab;
        }
        this.router.navigate(['/', tenantCode, 'lob-edit', lobCode], { queryParams });
        return;
      }
    }

    this.router.navigate(['/', tenantCode, 'admin', 'rules']);
  }
}
