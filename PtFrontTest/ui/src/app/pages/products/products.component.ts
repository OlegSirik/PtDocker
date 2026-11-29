import { Component, OnInit, TemplateRef, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { TuiTable } from '@taiga-ui/addon-table';
import {
  TuiButton,
  TuiDialogService,
  TuiInput,
  TuiNotificationService,
  TuiTextfield,
  TuiTitle,
} from '@taiga-ui/core';
import { TuiChevron, TuiDataListWrapper, TuiSelect } from '@taiga-ui/kit';
import { CatalogService, apiError } from '../../core/catalog.service';
import { BusinessLine, InsuranceCompany, Product, ProductListItem } from '../../core/models';

@Component({
  selector: 'app-products',
  imports: [
    FormsModule,
    TuiTable,
    TuiButton,
    TuiInput,
    TuiTextfield,
    TuiTitle,
    TuiChevron,
    TuiDataListWrapper,
    TuiSelect,
  ],
  templateUrl: './products.component.html',
})
export class ProductsComponent implements OnInit {
  private readonly catalog = inject(CatalogService);
  private readonly router = inject(Router);
  private readonly dialogs = inject(TuiDialogService);
  private readonly alerts = inject(TuiNotificationService);

  readonly companies = signal<InsuranceCompany[]>([]);
  readonly products = signal<ProductListItem[]>([]);
  readonly status = signal('');
  readonly search = signal('');
  readonly insComp = signal<number | null>(null);
  readonly page = signal(0);

  lobs: BusinessLine[] = [];
  createLob = '';
  createCode = '';
  createName = '';
  createError = '';

  readonly pageSize = 25;

  async ngOnInit(): Promise<void> {
    await Promise.all([this.loadCompanies(), this.loadProducts()]);
  }

  filtered(): ProductListItem[] {
    const q = this.search().trim().toLowerCase();
    const rows = this.products();
    if (!q) {
      return rows;
    }
    return rows.filter((p) =>
      [p.name, p.code, p.lob].some((v) => String(v || '').toLowerCase().includes(q)),
    );
  }

  pageRows(): ProductListItem[] {
    const rows = this.filtered();
    const start = this.page() * this.pageSize;
    return rows.slice(start, start + this.pageSize);
  }

  pageLabel(): string {
    const total = this.filtered().length;
    if (!total) {
      return 'Нет продуктов';
    }
    const pages = Math.max(1, Math.ceil(total / this.pageSize));
    return `${this.page() + 1} / ${pages} · ${total}`;
  }

  canPrev(): boolean {
    return this.page() > 0;
  }

  canNext(): boolean {
    return (this.page() + 1) * this.pageSize < this.filtered().length;
  }

  onSearch(value: string): void {
    this.search.set(value);
    this.page.set(0);
  }

  toggleCompany(id: number | undefined): void {
    if (id == null) {
      return;
    }
    this.insComp.set(this.insComp() === id ? null : id);
    this.page.set(0);
    void this.loadProducts();
  }

  versionToOpen(row: ProductListItem): number {
    if (row.devVersionNo != null) {
      return row.devVersionNo;
    }
    if (row.prodVersionNo != null) {
      return row.prodVersionNo;
    }
    return 0;
  }

  open(row: ProductListItem): void {
    if (row.id == null) {
      return;
    }
    void this.router.navigate(['/products', row.id, 'version', this.versionToOpen(row)]);
  }

  async remove(row: ProductListItem, event: Event): Promise<void> {
    event.stopPropagation();
    if (row.id == null) {
      return;
    }
    if (!window.confirm(`Удалить продукт «${row.name || row.code}»?`)) {
      return;
    }
    try {
      await this.catalog.remove(row.id);
      await this.loadProducts();
    } catch (err) {
      this.status.set(apiError(err, 'Ошибка при удалении'));
    }
  }

  async openCreate(template: TemplateRef<unknown>): Promise<void> {
    this.createError = '';
    this.createCode = '';
    this.createName = '';
    try {
      if (!this.lobs.length) {
        this.lobs = await this.catalog.lobs();
      }
    } catch (err) {
      this.alerts.open(apiError(err, 'Не удалось загрузить линии бизнеса'), { appearance: 'negative' }).subscribe();
      return;
    }
    this.createLob = this.lobs[0]?.mpCode ?? '';
    this.dialogs.open(template, { size: 'm' }).subscribe();
  }

  lobCodes(): string[] {
    return this.lobs.map((line) => line.mpCode);
  }

  lobLabel = (code: string): string => {
    const line = this.lobs.find((item) => item.mpCode === code);
    return line ? `${line.mpCode} — ${line.mpName || ''}` : code;
  };

  async create(observer: { complete(): void }): Promise<void> {
    this.createError = '';
    const payload: Product = {
      lob: this.createLob,
      code: this.createCode.trim(),
      name: this.createName.trim(),
      versionNo: 1,
      waitingPeriod: {},
      policyTerm: {},
      numberGenerator: { mask: '', maxValue: 0, resetPolicy: 'MONTHLY', xorMask: '' },
      quoteValidator: [],
      saveValidator: [],
      packages: [],
      vars: [],
      rules: { insuredEqualsPolicyHolder: false },
    };
    if (!payload.lob || !payload.code || !payload.name) {
      this.createError = 'Заполните линию, код и название';
      return;
    }
    try {
      const created = await this.catalog.create(payload);
      observer.complete();
      await this.router.navigate(['/products', created.id, 'version', created.versionNo ?? 1]);
    } catch (err) {
      this.createError = apiError(err, 'Ошибка создания продукта');
    }
  }

  private async loadCompanies(): Promise<void> {
    try {
      this.companies.set(await this.catalog.companies());
    } catch (err) {
      this.status.set(apiError(err, 'Не удалось загрузить страховые компании'));
    }
  }

  private async loadProducts(): Promise<void> {
    this.status.set('Загрузка...');
    try {
      this.products.set(await this.catalog.products(this.insComp()));
      this.status.set('');
    } catch (err) {
      this.products.set([]);
      this.status.set(apiError(err, 'Ошибка загрузки продуктов'));
    }
  }
}
