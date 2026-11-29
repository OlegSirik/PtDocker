import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  TuiButton,
  TuiCheckbox,
  TuiInput,
  TuiNotificationService,
  TuiTextfield,
  TuiTitle,
} from '@taiga-ui/core';
import { TuiChevron, TuiDataListWrapper, TuiSelect } from '@taiga-ui/kit';

import { CatalogService, apiError } from '../../core/catalog.service';
import { InsuranceCompany, PolicyForm, Product } from '../../core/models';

@Component({
  selector: 'app-product-edit',
  imports: [
    FormsModule,
    TuiButton,
    TuiCheckbox,
    TuiInput,
    TuiTextfield,
    TuiTitle,
    TuiChevron,
    TuiDataListWrapper,
    TuiSelect,
  ],
  templateUrl: './product-edit.component.html',
})
export class ProductEditComponent implements OnInit {
  private readonly catalog = inject(CatalogService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly alerts = inject(TuiNotificationService);

  readonly status = signal('');
  readonly dirty = signal(false);
  product: Product | null = null;
  companies: InsuranceCompany[] = [];
  forms: PolicyForm[] = [];

  readonly waitTypes = ['RANGE', 'LIST', 'NEXT_MONTH'];
  readonly termTypes = ['RANGE', 'LIST'];
  readonly resetPolicies = ['YEARLY', 'MONTHLY'];

  async ngOnInit(): Promise<void> {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    const versionNo = Number(this.route.snapshot.paramMap.get('versionNo'));
    this.status.set('Загрузка...');
    try {
      const [product, companies, forms] = await Promise.all([
        this.catalog.product(id, versionNo),
        this.catalog.companies().catch(() => [] as InsuranceCompany[]),
        this.catalog.forms().catch(() => [] as PolicyForm[]),
      ]);
      this.product = this.normalize(product);
      this.companies = companies;
      this.forms = forms;
      this.dirty.set(false);
      this.status.set('');
    } catch (err) {
      this.status.set(apiError(err, 'Не удалось открыть продукт'));
    }
  }

  get locked(): boolean {
    return this.product?.versionStatus === 'PROD';
  }

  get typesDiffer(): boolean {
    const product = this.product;
    if (!product) {
      return false;
    }
    return (product.phType || '') !== (product.ioType || '');
  }

  markDirty(): void {
    this.dirty.set(true);
  }

  companyIds(): Array<number | null> {
    return [null, ...this.companies.map((company) => company.id ?? null).filter((id) => id != null)];
  }

  companyLabel = (id: number | null): string => {
    if (id == null) {
      return '— не выбрано —';
    }
    const company = this.companies.find((item) => item.id === id);
    return company ? `${company.name || ''} (${company.code || ''})` : String(id);
  };

  formIds(): Array<string | null> {
    return [null, ...this.forms.map((form) => form.pageId)];
  }

  formLabel = (pageId: string | null): string => {
    if (!pageId) {
      return '— не выбрано —';
    }
    const form = this.forms.find((item) => item.pageId === pageId);
    return form ? `${form.title || form.pageId} (${form.pageId})` : pageId;
  };

  waitLabel = (code: string): string => {
    const labels: Record<string, string> = {
      RANGE: 'Допустимый диапазон',
      LIST: 'Список возможных значений',
      NEXT_MONTH: '1 число следующего месяца',
    };
    return labels[code] || code;
  };

  async save(): Promise<void> {
    const product = this.product;
    if (!product || this.locked) {
      return;
    }
    if (!product.name || !product.lob || !product.code) {
      this.status.set('Заполните наименование, линию бизнеса и код');
      return;
    }
    this.status.set('Сохранение...');
    try {
      this.product = this.normalize(await this.catalog.save(product));
      this.dirty.set(false);
      this.status.set('Продукт обновлен');
      this.alerts.open('Продукт обновлен', { appearance: 'positive' }).subscribe();
    } catch (err) {
      this.status.set(apiError(err, 'Ошибка обновления продукта'));
    }
  }

  async publish(): Promise<void> {
    await this.command('publish', 'Версия выведена в прод');
  }

  async createVersion(): Promise<void> {
    await this.command('newVersion', 'Новая версия создана');
  }

  async removeVersion(): Promise<void> {
    const product = this.product;
    if (!product?.id || this.locked) {
      return;
    }
    if (!window.confirm('Удалить эту версию?')) {
      return;
    }
    try {
      await this.catalog.removeVersion(product.id, product.versionNo);
      await this.router.navigate(['/products']);
    } catch (err) {
      this.status.set(apiError(err, 'Ошибка удаления версии'));
    }
  }

  back(): void {
    void this.router.navigate(['/products']);
  }

  private async command(kind: 'publish' | 'newVersion', okText: string): Promise<void> {
    const product = this.product;
    if (!product?.id) {
      return;
    }
    this.status.set('Выполнение...');
    try {
      const next = await this.catalog[kind](product.id, product.versionNo);
      this.status.set(okText);
      if (next?.id != null && next.versionNo != null && (next.id !== product.id || next.versionNo !== product.versionNo)) {
        await this.router.navigate(['/products', next.id, 'version', next.versionNo]);
        return;
      }
      this.product = this.normalize(next);
      this.dirty.set(false);
    } catch (err) {
      this.status.set(apiError(err, 'Ошибка'));
    }
  }

  private normalize(product: Product): Product {
    product.waitingPeriod = product.waitingPeriod ?? {};
    product.policyTerm = product.policyTerm ?? {};
    product.numberGenerator = product.numberGenerator ?? { mask: '', maxValue: 0, resetPolicy: 'MONTHLY', xorMask: '' };
    product.rules = product.rules ?? { insuredEqualsPolicyHolder: false };
    return product;
  }
}
