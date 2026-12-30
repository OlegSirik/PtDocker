import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

import { FormsModule } from '@angular/forms';
import { MatTabsModule } from '@angular/material/tabs';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatTableModule } from '@angular/material/table';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatDialogModule, MatDialog } from '@angular/material/dialog';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonToggleModule } from '@angular/material/button-toggle';

import { CalculatorService, Calculator, CalculatorVar, CalculatorFormula, FormulaLine, CalculatorCoefficient, CoefficientColumn, CoefficientDataRow, CalculatorTemplate } from '../../shared/services/calculator.service';
import { VarDialogComponent } from './var-dialog/var-dialog.component';
import { FormulaDialogComponent } from './formula-dialog/formula-dialog.component';
import { LineDialogComponent } from './line-dialog/line-dialog.component';
import { CoefficientDialogComponent } from './coefficient-dialog/coefficient-dialog.component';
import { ColumnDialogComponent } from './column-dialog/column-dialog.component';
import { SqlDialogComponent } from './sql-dialog/sql-dialog.component';
import { TemplateNameDialogComponent } from './template-name-dialog/template-name-dialog.component';
import { Product, ProductService } from '../../shared/services/product.service';
import { LlmCalculatorAssistResponse, LlmService } from '../../shared/services/api/llm.service';
import { TenantLlmConfigService } from '../../shared/services/api/tenant-llm-config.service';
import { resolveLlmErrorMessage } from '../../shared/utils/llm-error.util';
import { TextProcessorService } from './text-processor';

import * as XLSX from 'xlsx';

@Component({
    selector: 'app-calculator',
    imports: [
    FormsModule,
    MatTabsModule,
    MatCardModule,
    MatButtonModule,
    MatIconModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatTableModule,
    MatPaginatorModule,
    MatDialogModule,
    MatBadgeModule,
    MatButtonToggleModule
],
    templateUrl: './calculator.component.html',
    styleUrls: ['./calculator.component.scss']
})
export class CalculatorComponent implements OnInit {
  product: Product | null = null;

  productName: string = '';
  packageName: string = '';
  
  calculator: Calculator = {
    productId: '',
    productCode: '',
    versionNo: '',
    packageNo: '',
    vars: [],
    formulas: [],
    coefficients: []
  };

  hasChanges = false;
  calculatorNotFound = false;
  calculatorTemplates: CalculatorTemplate[] = [];
  templatesLoading = false;
  creatingCalculator = false;
  updatingTemplateName = false;

  /** LOB продукта (для createTemplate на бэкенде) */
  productLob: string | null = null;
  templateSaving = false;
  deletingCalculator = false;

  // Dropdown options
  varTypeOptions: string[] = [];
  conditionOperatorOptions: string[] = [];
  expressionOperatorOptions: string[] = [];
  postProcessorOptions: string[] = [];
  sortOrderOptions: string[] = [];

  // Vars table
  varsDisplayedColumns = ['varCode', 'varName', 'varType', 'varDataType', 'varValue', 'actions'];
  varsSearchText = '';
  varsPageSize = 10;
  varsPageIndex = 0;
  filteredVars: CalculatorVar[] = [];
  paginatedVars: CalculatorVar[] = [];

  // Constants
  get constants(): CalculatorVar[] {
    return (this.calculator.vars ?? []).filter(
      (v): v is CalculatorVar => !!v && this.resolveVarKind(v) === 'CONST'
    );
  }

  /** varKind с fallback на legacy kind/varType. */
  resolveVarKind(v: CalculatorVar): string {
    return v.varKind ?? v.kind ?? v.varType ?? '';
  }

  /** Редактировать/удалять в UI можно только VAR и CONST. */
  isEditableVar(v: CalculatorVar): boolean {
    const k = this.resolveVarKind(v);
    return k === 'VAR' || k === 'CONST';
  }

  // Formulas table
  formulasDisplayedColumns = ['varCode', 'varName', 'actions'];
  formulasSearchText = '';
  formulasPageSize = 10;
  formulasPageIndex = 0;
  filteredFormulas: CalculatorFormula[] = [];
  paginatedFormulas: CalculatorFormula[] = [];
  selectedFormulaIndex = 0;

  // Formula lines table
  linesDisplayedColumns = ['nr', 'condition', 'expressionResult', 'expressionLeft', 'expressionOperator', 'expressionRight', 'postProcessor', 'actions'];
  linesSearchText = '';
  linesPageSize = 200;
  linesPageIndex = 0;
  filteredLines: FormulaLine[] = [];
  paginatedLines: FormulaLine[] = [];

  // Text processor
  textProcessorContent: string = '';

  askingLlm = false;
  llmReady = true;
  /** Карта LLM-агента на вкладке «Тариф» (скрыта по умолчанию). */
  showLlmAgentCard = false;

  // Lines table: toggle Текст (varName) / Код (varCode)
  varDisplayMode: 'text' | 'code' = 'text';

  // Coefficients table
  coefficientsDisplayedColumns = ['varCode', 'varName', 'altVarName', 'altVarValue', 'actions'];
  coefficientsSearchText = '';
  coefficientsPageSize = 10;
  coefficientsPageIndex = 0;
  filteredCoefficients: CalculatorCoefficient[] = [];
  paginatedCoefficients: CalculatorCoefficient[] = [];
  selectedCoefficientIndex = -1;

  // Coefficient columns table
  columnsDisplayedColumns = ['nr', 'conditionOperator', 'varCode',  'sortOrder', 'varName', 'actions'];
  columnsSearchText = '';
  columnsPageSize = 10;
  columnsPageIndex = 0;
  filteredColumns: CoefficientColumn[] = [];
  paginatedColumns: CoefficientColumn[] = [];
  selectedColumnCoefficientCode: string | null = null;

  // Coefficient data dynamic table
  coefficientDataVisible = false;
  coefficientDataColumns: string[] = ['col1','col2'];
  coefficientDataIndexByNr: Record<number, number> = {};
  coefficientDataColumnsSorted: CoefficientColumn[] = [];
  coefficientDataRows: CoefficientDataRow[] = [];
  filteredCoefficientData: CoefficientDataRow[] = [];
  paginatedCoefficientData: CoefficientDataRow[] = [];
  coefficientDataSearchText = '';
  coefficientDataPageSize = 10;
  coefficientDataPageIndex = 0;
  selectedCoefficientCode: string | null = null;

  constructor(
    private route: ActivatedRoute,
    private router: Router,
    private calculatorService: CalculatorService,
    private productService: ProductService,
    private dialog: MatDialog,
    private snackBar: MatSnackBar,
    private textProcessorService: TextProcessorService,
    private llmService: LlmService,
    private tenantLlmConfigService: TenantLlmConfigService
  ) {}

  ngOnInit(): void {
    this.loadLlmStatus();
    this.loadDropdownOptions();
    
    const productId = this.route.snapshot.paramMap.get('productId');
    const versionNo = this.route.snapshot.paramMap.get('versionNo');
    const packageNo = this.route.snapshot.paramMap.get('packageNo');
    
    if (productId && versionNo && packageNo) {
      this.loadProductVersion(productId, versionNo);
      this.loadCalculator(productId, versionNo, packageNo);
    }
  }

  loadDropdownOptions(): void {
    this.calculatorService.getVarTypeOptions().subscribe(options => this.varTypeOptions = options);
    this.calculatorService.getConditionOperatorOptions().subscribe(options => this.conditionOperatorOptions = options);
    this.calculatorService.getExpressionOperatorOptions().subscribe(options => this.expressionOperatorOptions = options);
    this.calculatorService.getPostProcessorOptions().subscribe(options => this.postProcessorOptions = options);
    this.calculatorService.getSortOrderOptions().subscribe(options => this.sortOrderOptions = options);
  }

  loadCalculator(productId: string, versionNo: string, packageNo: string): void {
    this.calculatorNotFound = false;
    this.calculatorTemplates = [];
    this.calculatorService.getCalculator(productId, versionNo, packageNo).subscribe({
      next: (calculator) => {
        this.calculatorNotFound = false;
        this.calculator = calculator;
        
        this.updateTables();
        this.refreshProductLob(productId, versionNo);
      },
      error: (error) => {
        if ((error as any)?.status === 404) {
          this.calculatorNotFound = true;
          this.loadTemplatesForCurrentProduct(productId, versionNo);
          return;
        }
      }

    });
  }

  loadProductVersion(productId: string, versionNo: string): void {
    this.productService.getProduct(+productId, +versionNo).subscribe({
      next: (product) => {
        this.product = product;
        const packageName = product.packages?.find(p => p.code === this.calculator.packageNo)?.name ?? '';
        this.productName = product.name ?? '';
        this.packageName = packageName ?? '';
      },
      error: () => {
        this.product = null;
      }
    });
  }


  updateChanges(): void {
    this.hasChanges = true;
  }

  updateConstantValue(constant: CalculatorVar, newValue: string): void {
    const varIndex = this.calculator.vars.findIndex(v => v.varCode === constant.varCode);
    if (varIndex !== -1) {
      this.calculator.vars[varIndex].varValue = newValue;
      this.updateChanges();
    }
  }

  private refreshProductLob(productId: string, versionNo: string): void {
    this.productService.getProduct(+productId, +versionNo).subscribe({
      next: (product) => {
        this.productLob = product.lob ?? null;
      },
      error: () => {
        this.productLob = null;
      }
    });
  }

  private loadTemplatesForCurrentProduct(productId: string, versionNo: string): void {
    this.templatesLoading = true;
    this.productService.getProduct(+productId, +versionNo).subscribe({
      next: (product) => {
        const lob = product.lob;
        this.productLob = lob ?? null;
        if (!lob) {
          this.templatesLoading = false;
          this.calculatorTemplates = [];
          return;
        }
        this.calculatorService.getTemplates(lob).subscribe({
          next: (templates) => {
            this.calculatorTemplates = templates ?? [];
            this.templatesLoading = false;
          },
          error: () => {
            this.calculatorTemplates = [];
            this.templatesLoading = false;
            this.snackBar.open('Ошибка загрузки шаблонов калькулятора', 'Закрыть', { duration: 3000 });
          }
        });
      },
      error: () => {
        this.templatesLoading = false;
        this.calculatorTemplates = [];
        this.snackBar.open('Не удалось определить LOB текущего продукта', 'Закрыть', { duration: 3000 });
      }
    });
  }

  createCalculatorFromNotFound(): void {
    const productId = this.route.snapshot.paramMap.get('productId');
    const versionNo = this.route.snapshot.paramMap.get('versionNo');
    const packageNo = this.route.snapshot.paramMap.get('packageNo');
    if (!productId || !versionNo || !packageNo) {
      this.snackBar.open('Не удалось определить параметры калькулятора', 'Закрыть', { duration: 3000 });
      return;
    }
    this.creatingCalculator = true;
    this.calculatorService.createCalculator(productId, versionNo, packageNo).subscribe({
      next: () => {
        this.creatingCalculator = false;
        window.location.reload();
      },
      error: () => {
        this.creatingCalculator = false;
        this.snackBar.open('Ошибка создания калькулятора', 'Закрыть', { duration: 3000 });
      }
    });
  }

  createCalculatorFromTemplate(template: CalculatorTemplate): void {
    const productId = this.route.snapshot.paramMap.get('productId');
    const versionNo = this.route.snapshot.paramMap.get('versionNo');
    const packageNo = this.route.snapshot.paramMap.get('packageNo');
    if (!productId || !versionNo || !packageNo) {
      this.snackBar.open('Не удалось определить параметры калькулятора', 'Закрыть', { duration: 3000 });
      return;
    }
    if (!template?.calculatorId) {
      this.snackBar.open('Шаблон не содержит calculatorId', 'Закрыть', { duration: 3000 });
      return;
    }
    this.creatingCalculator = true;
    this.calculatorService.createCalculator(productId, versionNo, packageNo, template.calculatorId).subscribe({
      next: () => {
        this.creatingCalculator = false;
        window.location.reload();
      },
      error: () => {
        this.creatingCalculator = false;
        this.snackBar.open('Ошибка создания калькулятора из шаблона', 'Закрыть', { duration: 3000 });
      }
    });
  }

  editTemplateName(template: CalculatorTemplate): void {
    if (!template?.calculatorId) {
      this.snackBar.open('Не удалось определить id шаблона', 'Закрыть', { duration: 3000 });
      return;
    }

    const dialogRef = this.dialog.open(TemplateNameDialogComponent, {
      width: '520px',
      data: {
        templateName: template.calculatorName ?? ''
      }
    });

    dialogRef.afterClosed().subscribe((newName?: string) => {
      if (!newName || newName === (template.calculatorName ?? '')) {
        return;
      }

      this.updatingTemplateName = true;
      this.calculatorService.updateTemplateName(template.calculatorId as number, newName).subscribe({
        next: (updatedTemplate) => {
          const updatedName = updatedTemplate?.calculatorName ?? newName;

          // Update visible row immediately.
          this.calculatorTemplates = this.calculatorTemplates.map(t => {
            if (t === template) {
              return { ...t, calculatorName: updatedName };
            }
            return t;
          });

          // Reload list from backend to guarantee actual data is shown.
          const productId = this.route.snapshot.paramMap.get('productId');
          const versionNo = this.route.snapshot.paramMap.get('versionNo');
          if (productId && versionNo) {
            this.loadTemplatesForCurrentProduct(productId, versionNo);
          }

          this.updatingTemplateName = false;
          this.snackBar.open('Имя шаблона обновлено', 'Закрыть', { duration: 2500 });
        },
        error: () => {
          this.updatingTemplateName = false;
          this.snackBar.open('Ошибка обновления имени шаблона', 'Закрыть', { duration: 3000 });
        }
      });
    });
  }

  deleteTemplate(template: CalculatorTemplate): void {
    if (!template?.calculatorId) {
      this.snackBar.open('Не удалось определить id шаблона', 'Закрыть', { duration: 3000 });
      return;
    }
    this.updatingTemplateName = true;
    this.calculatorService.deleteTemplate(template.calculatorId as number).subscribe({
      next: () => {
        this.calculatorTemplates = this.calculatorTemplates.filter(t => t !== template);
        this.updatingTemplateName = false;
        this.snackBar.open('Шаблон удален', 'Закрыть', { duration: 2500 });
      },
      error: () => {
        this.updatingTemplateName = false;
        this.snackBar.open('Ошибка удаления шаблона', 'Закрыть', { duration: 3000 });
      }
    });
  }


  templateFormulaTexts(template: CalculatorTemplate): { name: string; text: string }[] {
    const calculator = template?.calculator;
    const formulas = calculator?.formulas ?? [];
    const vars = calculator?.vars ?? [];
    return formulas
      .filter((formula): formula is CalculatorFormula => !!formula)
      .map((formula) => ({
        name: formula.varName || formula.varCode || '',
        text: this.textProcessorService.toReadableText(formula.lines ?? [], vars)
      }));
  }

  makeTemplate(): void {
    const id = this.calculator.id;
    if (!id) {
      this.snackBar.open('Нет id калькулятора — сохраните продукт и откройте калькулятор снова', 'Закрыть', { duration: 4000 });
      return;
    }
    const run = (lob: string) => {
      this.templateSaving = true;
      this.calculatorService.createTemplate(lob, id).subscribe({
        next: (template) => {
          this.templateSaving = false;
          this.snackBar.open('Шаблон создан', 'Закрыть', { duration: 3000 });
        },
        error: () => {
          this.templateSaving = false;
          this.snackBar.open('Ошибка создания шаблона', 'Закрыть', { duration: 4000 });
        }
      });
    };
    if (this.productLob) {
      run(this.productLob);
      return;
    }
    this.productService.getProduct(+this.calculator.productId, +this.calculator.versionNo).subscribe({
      next: (product) => {
        const lob = product.lob;
        if (!lob) {
          this.snackBar.open('У продукта не задан LOB', 'Закрыть', { duration: 4000 });
          return;
        }
        this.productLob = lob;
        run(lob);
      },
      error: () => {
        this.snackBar.open('Не удалось загрузить продукт для определения LOB', 'Закрыть', { duration: 4000 });
      }
    });
  }

  deleteCalculator(): void {
    const productId = this.calculator.productId || this.route.snapshot.paramMap.get('productId');
    const versionNo = this.calculator.versionNo || this.route.snapshot.paramMap.get('versionNo');
    const packageNo = this.calculator.packageNo || this.route.snapshot.paramMap.get('packageNo');
    if (!productId || !versionNo || !packageNo) {
      return;
    }
    if (!confirm('Удалить калькулятор пакета?')) {
      return;
    }
    this.deletingCalculator = true;
    this.calculatorService.deleteCalculator(productId, versionNo, packageNo).subscribe({
      next: () => {
        this.clearPackageCalculatorLink(productId, versionNo, packageNo);
      },
      error: () => {
        this.deletingCalculator = false;
        this.snackBar.open('Ошибка удаления калькулятора', 'Закрыть', { duration: 3000 });
      }
    });
  }

  private clearPackageCalculatorLink(productId: string, versionNo: string, packageNo: string): void {
    const leave = () => {
      this.deletingCalculator = false;
      const tenant = this.route.parent?.snapshot.paramMap.get('tenantId');
      this.router.navigate(['/', tenant, 'product', productId, 'version', versionNo]);
    };
    const clear = (product: Product | null) => {
      const pkg = product?.packages?.find(p => p.code === packageNo);
      if (!product?.id || product.versionNo == null || !pkg) {
        leave();
        return;
      }
      this.productService.updatePackage(
        product.id,
        product.versionNo,
        packageNo,
        { ...pkg, calculatorId: null },
        product.lockVersion
      ).subscribe({
        next: () => leave(),
        error: () => leave()
      });
    };
    if (this.product) {
      clear(this.product);
      return;
    }
    this.productService.getProduct(+productId, +versionNo).subscribe({
      next: (product) => clear(product),
      error: () => leave()
    });
  }

  save(): void {
    const invalid = (this.calculator.coefficients ?? []).find((coefficient) => {
      const columns = coefficient.columns ?? [];
      const numbers = new Set(columns.map((column) => String(column.nr ?? '').trim()).filter(Boolean));
      if (numbers.size !== columns.length) {
        return true;
      }
      const arrayColumn = columns.some(
        (column) => (column.varDataType ?? '').toUpperCase() === 'ARRAY_STRING',
      );
      if (!arrayColumn) {
        return false;
      }
      const operatorOk = columns
        .filter((column) => (column.varDataType ?? '').toUpperCase() === 'ARRAY_STRING')
        .every((column) => (column.conditionOperator ?? '').toUpperCase() === 'IN');
      const aggregate = (coefficient.resultAggregate ?? '').toUpperCase();
      return !operatorOk || !['SUM', 'MAX', 'MIN', 'AVG'].includes(aggregate);
    });
    if (invalid) {
      this.snackBar.open(
        'Номера колонок должны быть уникальны. Колонка ARRAY_STRING допускает только IN и требует агрегацию SUM, MAX, MIN или AVG',
        'Закрыть',
        { duration: 4500 },
      );
      return;
    }
    this.calculatorService.updateCalculator(this.calculator).subscribe({
      next: (updatedCalculator) => {
        this.calculator = this.normalizeCalculator(updatedCalculator);
        this.hasChanges = false;
        this.syncSelectionAfterCalculatorReplace();
        this.updateTables();
        this.snackBar.open('Калькулятор сохранен успешно', 'Закрыть', { duration: 3000 });
      },
      error: (error) => {
        console.error('Error saving calculator:', error);
        this.snackBar.open('Ошибка сохранения калькулятора', 'Закрыть', { duration: 3000 });
      }
    });
  }

  saveToFile(): void {
    const dataStr = JSON.stringify(this.calculator, null, 2);
    const dataBlob = new Blob([dataStr], { type: 'application/json' });
    const url = URL.createObjectURL(dataBlob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `calculator_${this.calculator.productCode}_${this.calculator.versionNo}_${this.calculator.packageNo}_${Date.now()}.json`;
    link.click();
    URL.revokeObjectURL(url);
    this.snackBar.open('JSON файл сохранен', 'Закрыть', { duration: 2000 });
  }

  loadFromFile(): void {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.json';
    input.onchange = (event: any) => {
      const file = event.target.files[0];
      if (file) {
        const reader = new FileReader();
        reader.onload = (e: any) => {
          try {
            const jsonData = JSON.parse(e.target.result);

            jsonData.id = this.calculator.id;
            jsonData.productId = this.calculator.productId;
            jsonData.productCode = this.calculator.productCode;
            jsonData.versionNo = this.calculator.versionNo;
            jsonData.packageNo = this.calculator.packageNo;

            this.calculator = { ...this.calculator, ...jsonData };
            this.updateTables();
            this.updateChanges();
            this.snackBar.open('JSON файл загружен успешно', 'Закрыть', { duration: 2000 });
          } catch (error) {
            console.error('Error parsing JSON:', error);
            this.snackBar.open('Ошибка при загрузке JSON файла', 'Закрыть', { duration: 3000 });
          }
        };
        reader.readAsText(file);
      }
    };
    input.click();
  }

  // Vars methods
  addVar(): void {
    const dialogRef = this.dialog.open(VarDialogComponent, {
      width: '700px',
      minWidth: '700px',
      data: {
        isNew: true,
        varTypeOptions: this.varTypeOptions
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        // Check if varCode is unique
        const existingVar = this.calculator.vars.find(v => v.varCode === result.varCode);
        if (existingVar) {
          this.snackBar.open('Код переменной должен быть уникальным', 'Закрыть', { duration: 3000 });
          return;
        }
        
        if (!result.varKind) {
          result.varKind = (result.kind ?? result.varType ?? 'VAR') as CalculatorVar['varKind'];
        }
        this.calculator.vars.push(result);
        this.updateVarsTable();
        this.updateChanges();
      }
    });
  }

  editVar(varItem: CalculatorVar, index: number): void {
    if (!this.isEditableVar(varItem)) {
      return;
    }
    const dialogRef = this.dialog.open(VarDialogComponent, {
      width: '700px',
      minWidth: '700px',
      data: {
        varItem: varItem,
        isNew: false,
        varTypeOptions: this.varTypeOptions
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        // Find the actual index in calculator.vars array by varCode
        const actualIndex = this.calculator.vars.findIndex(v => v.varCode === varItem.varCode);
        if (actualIndex === -1) {
          return;
        }
        
        // Check if varCode is unique (excluding current item)
        const existingVar = this.calculator.vars.find((v, i) => i !== actualIndex && v.varCode === result.varCode);
        if (existingVar) {
          this.snackBar.open('Код переменной должен быть уникальным', 'Закрыть', { duration: 3000 });
          return;
        }
        
        this.calculator.vars[actualIndex] = result;
        this.updateVarsTable();
        this.updateChanges();
      }
    });
  }

  deleteVar(varItem: CalculatorVar, index: number): void {
    if (!this.isEditableVar(varItem)) {
      return;
    }
    if (confirm('Удалить переменную?')) {
      // Find the actual index in calculator.vars array by varCode
      const actualIndex = this.calculator.vars.findIndex(v => v.varCode === varItem.varCode);
      if (actualIndex !== -1) {
        this.calculator.vars.splice(actualIndex, 1);
        this.updateVarsTable();
        this.updateChanges();
      }
    }
  }

  newCalculatorVar(varItem: CalculatorVar): void {
    const existingVar = this.calculator.vars.find(v => v.varCode === varItem.varCode);
        if (existingVar) {
          this.snackBar.open('Код переменной должен быть уникальным', 'Закрыть', { duration: 3000 });
          return;
        }
    this.calculator.vars.push(varItem);
    this.updateVarsTable();
    this.updateChanges();
  }

  updateVarsTable(): void {
    this.filteredVars = this.calculator.vars.filter(item =>
      (item.varCode && item.varCode.toLowerCase().includes(this.varsSearchText.toLowerCase())) ||
      (item.varName && item.varName.toLowerCase().includes(this.varsSearchText.toLowerCase())) ||
      (this.resolveVarKind(item).toLowerCase().includes(this.varsSearchText.toLowerCase()))
    );
    this.updateVarsPagination();
  }

  onVarsPageChange(event: PageEvent): void {
    this.varsPageSize = event.pageSize;
    this.varsPageIndex = event.pageIndex;
    this.updateVarsPagination();
  }

  updateVarsPagination(): void {
    const startIndex = this.varsPageIndex * this.varsPageSize;
    this.paginatedVars = this.filteredVars.slice(startIndex, startIndex + this.varsPageSize);
  }

  // Formulas methods
  addFormula(): void {
    const dialogRef = this.dialog.open(FormulaDialogComponent, {
      width: '600px',
      data: {
        isNew: true,
        vars: this.calculator.vars
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        this.calculator.formulas.push(result);
        this.updateFormulasTable();
        this.updateChanges();
      }
    });
  }

  editFormula(formula: CalculatorFormula, index: number): void {
    const dialogRef = this.dialog.open(FormulaDialogComponent, {
      width: '600px',
      data: {
        formula: formula,
        isNew: false,
        vars: this.calculator.vars
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        this.calculator.formulas[index] = result;
        this.updateFormulasTable();
        this.updateChanges();
      }
    });
  }

  deleteFormula(formula: CalculatorFormula, index: number): void {
    if (confirm('Удалить формулу?')) {
      this.calculator.formulas.splice(index, 1);
      this.updateFormulasTable();
      this.updateChanges();
    }
  }

  showLines(formula: CalculatorFormula, index: number): void {
    this.selectedFormulaIndex = index;
    this.updateLinesTable();
  }

  updateFormulasTable(): void {
    this.filteredFormulas = this.calculator.formulas.filter(item =>
      (item.varCode && item.varCode.toLowerCase().includes(this.formulasSearchText.toLowerCase())) ||
      (item.varName && item.varName.toLowerCase().includes(this.formulasSearchText.toLowerCase()))
    );
    this.updateFormulasPagination();
  }

  onFormulasPageChange(event: PageEvent): void {
    this.formulasPageSize = event.pageSize;
    this.formulasPageIndex = event.pageIndex;
    this.updateFormulasPagination();
  }

  updateFormulasPagination(): void {
    const startIndex = this.formulasPageIndex * this.formulasPageSize;
    this.paginatedFormulas = this.filteredFormulas.slice(startIndex, startIndex + this.formulasPageSize);
  }

  // Lines methods
  addLine(): void {
    const dialogRef = this.dialog.open(LineDialogComponent, {
      width: '1000px',
      maxWidth: '1000px',
      data: {
        isNew: true,
        vars: this.calculator.vars.slice().sort((a, b) => a.varCode.localeCompare(b.varCode)),
        conditionOperatorOptions: this.conditionOperatorOptions,
        expressionOperatorOptions: this.expressionOperatorOptions,
        postProcessorOptions: this.postProcessorOptions,
        varDisplayMode: this.varDisplayMode
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        // Update var names based on selected var codes
        const updateVarNames = (varRef: any) => {
          const varItem = this.calculator.vars.find(v => v.varCode === varRef.varCode);
          if (varItem) {
            varRef.varName = varItem.varName;
          }
        };
        
        updateVarNames(result.conditionLeft);
        updateVarNames(result.conditionRight);
        updateVarNames(result.expressionResult);
        updateVarNames(result.expressionLeft);
        updateVarNames(result.expressionRight);
        
        this.calculator.formulas[this.selectedFormulaIndex].lines.push(result);
        this.updateLinesTable();
        this.updateChanges();
      }
    });
  }

  editLine(line: FormulaLine, index: number): void {
    const dialogRef = this.dialog.open(LineDialogComponent, {
      width: '1000px',
      maxWidth: '1000px',
      data: {
        line: line,
        isNew: false,
        vars: this.calculator.vars,
        conditionOperatorOptions: this.conditionOperatorOptions,
        expressionOperatorOptions: this.expressionOperatorOptions,
        postProcessorOptions: this.postProcessorOptions,
        varDisplayMode: this.varDisplayMode
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        // Update var names based on selected var codes
        const updateVarNames = (varRef: any) => {
          const varItem = this.calculator.vars.find(v => v.varCode === varRef.varCode);
          if (varItem) {
            varRef.varName = varItem.varName;
          }
        };
        
        updateVarNames(result.conditionLeft);
        updateVarNames(result.conditionRight);
        updateVarNames(result.expressionResult);
        updateVarNames(result.expressionLeft);
        updateVarNames(result.expressionRight);
        
        this.calculator.formulas[this.selectedFormulaIndex].lines[index] = result;
        this.updateLinesTable();
        this.updateChanges();
      }
    });
  }

  deleteLine(line: FormulaLine, index: number): void {
    if (confirm('Удалить строку?')) {
      this.calculator.formulas[this.selectedFormulaIndex].lines.splice(index, 1);
      this.updateLinesTable();
      this.updateChanges();
    }
  }

  toText(): void {
    if (this.selectedFormulaIndex === -1 || !this.calculator.formulas[this.selectedFormulaIndex]) {
      this.snackBar.open('Пожалуйста, выберите формулу', 'Закрыть', { duration: 3000 });
      return;
    }
    const lines = this.calculator.formulas[this.selectedFormulaIndex].lines;
    this.textProcessorContent = this.textProcessorService.toText(lines, this.calculator.vars);
  }

  toReadableText(): string {
    if (this.selectedFormulaIndex === -1 || !this.calculator.formulas[this.selectedFormulaIndex]) {
      return '';
    }
    const lines = this.calculator.formulas[this.selectedFormulaIndex].lines;
    return this.textProcessorService.toReadableText(lines, this.calculator.vars);
  }

  fromText(): void {
    if (this.selectedFormulaIndex === -1 || !this.calculator.formulas[this.selectedFormulaIndex]) {
      this.snackBar.open('Пожалуйста, выберите формулу', 'Закрыть', { duration: 3000 });
      return;
    }
    try {
      const lines = this.textProcessorService.fromText(
        this.textProcessorContent, 
        this.calculator.vars,
        this.conditionOperatorOptions,
        this.expressionOperatorOptions,
        this.postProcessorOptions
      );
      if (lines === null) {
        return;
      }
      this.calculator.formulas[this.selectedFormulaIndex].lines = lines;
      this.updateLinesTable();
      this.updateChanges();
      this.snackBar.open('Строки успешно импортированы', 'Закрыть', { duration: 3000 });
    } catch (error) {
      this.snackBar.open('Ошибка при импорте текста: ' + (error as Error).message, 'Закрыть', { duration: 5000 });
    }
  }

  updateLinesTable(): void {
    if (this.selectedFormulaIndex === -1 || !this.calculator.formulas[this.selectedFormulaIndex]) {
      this.filteredLines = [];
      this.paginatedLines = [];
      return;
    }
    const formula = this.calculator.formulas[this.selectedFormulaIndex];
    const lines = (formula.lines ?? []).slice();

    // Sort by nr (as number, fallback to 0 if not a number)
    lines.sort((a, b) => {
      const aNr = parseInt(a.nr, 10);
      const bNr = parseInt(b.nr, 10);
      return (isNaN(aNr) ? 0 : aNr) - (isNaN(bNr) ? 0 : bNr);
    });

    const search = this.linesSearchText.toLowerCase();

    this.filteredLines = lines.filter(item => {
      // nr as string
      const nrStr = (item.nr ?? '').toString().toLowerCase();
      // conditionLeft and expressionResult as varName or varCode if object, or string if string
      let conditionLeftStr = '';
      if (item.conditionLeft) {
        if (
          typeof item.conditionLeft === 'object' &&
          item.conditionLeft !== null &&
          'varName' in item.conditionLeft &&
          typeof (item.conditionLeft as any).varName === 'string'
        ) {
          conditionLeftStr = (item.conditionLeft as any).varName.toLowerCase();
        } else if (typeof item.conditionLeft === 'string') {
          conditionLeftStr = item.conditionLeft.toLowerCase();
        }
      }
      let expressionResultStr = '';
      if (item.expressionResult) {
        if (
          typeof item.expressionResult === 'object' &&
          item.expressionResult !== null &&
          'varName' in item.expressionResult &&
          typeof (item.expressionResult as any).varName === 'string'
        ) {
          expressionResultStr = (item.expressionResult as any).varName.toLowerCase();
        } else if (typeof item.expressionResult === 'string') {
          expressionResultStr = item.expressionResult.toLowerCase();
        }
      }
      return (
        (nrStr && nrStr.includes(search)) ||
        (conditionLeftStr && conditionLeftStr.includes(search)) ||
        (expressionResultStr && expressionResultStr.includes(search))
      );
    });
    this.updateLinesPagination();
  }

  showVarName(val: unknown): string {
    if (val == null) return '';
    if (typeof val === 'string') {
      if (this.varDisplayMode === 'code') return val;
      const found = this.calculator.vars?.find(v => v.varCode === val);
      return found?.varName ?? val;
    }
    if (typeof val === 'object' && val !== null) {
      const obj = val as { varCode?: string; varName?: string };
      return this.varDisplayMode === 'code' ? (obj.varCode ?? '') : (obj.varName ?? obj.varCode ?? '');
    }
    return String(val);
  }

  getSelectedCoefficientName(): string {
    const code = this.selectedCoefficientCode;
    if (!code) {
      return '';
    }
    const found = this.calculator.coefficients?.find((c) => c.varCode === code);
    return found?.varName || code;
  }

  /** Имя переменной по коду (без переключения text/code). */
  getVarDisplayName(varCode: string | null | undefined): string {
    if (!varCode) return '';
    const code = typeof varCode === 'string' ? varCode : String(varCode);
    const fromCalc = this.calculator.vars?.find((v) => v.varCode === code);
    if (fromCalc?.varName) {
      return fromCalc.varName;
    }
    const fromProduct = this.product?.vars?.find((v) => v.varCode === code);
    if (fromProduct?.varName) {
      return fromProduct.varName;
    }
    return code;
  }

  getConditionDisplay(line: FormulaLine): string {
    const left = this.showVarName(line.conditionLeft);
    const op = (line.conditionOperator ?? '').toString();
    const right = this.showVarName(line.conditionRight);
    return [left, op, right].filter(Boolean).join(' ').trim();
  }

  private resolveLineValue(val: unknown): string {
    if (val == null) return '';
    if (typeof val === 'string') return val;
    if (typeof val === 'object' && val !== null && 'varName' in val && typeof (val as any).varName === 'string') {
      return (val as any).varName;
    }
    if (typeof val === 'object' && val !== null && 'varCode' in val && typeof (val as any).varCode === 'string') {
      return (val as any).varCode;
    }
    return String(val);
  }

  onLinesPageChange(event: PageEvent): void {
    this.linesPageSize = event.pageSize;
    this.linesPageIndex = event.pageIndex;
    this.updateLinesPagination();
  }

  updateLinesPagination(): void {
    const startIndex = this.linesPageIndex * this.linesPageSize;
    this.paginatedLines = this.filteredLines.slice(startIndex, startIndex + this.linesPageSize);
  }

  // Coefficients methods
  addCoefficient(): void {
    const dialogRef = this.dialog.open(CoefficientDialogComponent, {
      width: '600px',
      data: {
        isNew: true,
        vars: this.calculator.vars
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        // result.varCode, varName
        const varItem: CalculatorVar = {
          varCode: result.varCode,
          varName: result.varName,
          varKind: 'COEFFICIENT',
          varValue: '',
          varDataType: 'NUMBER'
        };
        this.newCalculatorVar(varItem);

        this.calculator.coefficients.push(result);
        this.updateCoefficientsTable();
        this.updateChanges();
      }
    });
  }

  editCoefficient(coefficient: CalculatorCoefficient, index: number): void {
    const oldCode = coefficient.varCode;
    const oldName = coefficient.varName;
    const dialogRef = this.dialog.open(CoefficientDialogComponent, {
      width: '600px',
      data: {
        coefficient: coefficient,
        isNew: false,
        vars: this.calculator.vars
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (!result) {
        return;
      }

      const newCode = (result.varCode ?? '').trim();
      const newName = (result.varName ?? '').trim();
      if (!newCode || !newName) {
        return;
      }

      result.varCode = newCode;
      result.varName = newName;

      if (newCode !== oldCode) {
        const codeTaken =
          this.calculator.vars.some(v => v.varCode === newCode) ||
          this.calculator.coefficients.some((c, i) => i !== index && c.varCode === newCode);
        if (codeTaken) {
          this.snackBar.open('Код переменной должен быть уникальным', 'Закрыть', { duration: 3000 });
          return;
        }
      }

      this.calculator.coefficients[index] = result;

      const varItem = this.calculator.vars.find(v => v.varCode === oldCode);
      if (varItem) {
        if (newCode !== oldCode) {
          varItem.varCode = newCode;
        }
        if (newName !== oldName) {
          varItem.varName = newName;
        }
        this.updateVarsTable();
      }

      if (newCode !== oldCode) {
        this.renameVarCodeInFormulas(oldCode, newCode);
        if (this.selectedCoefficientCode === oldCode) {
          this.selectedCoefficientCode = newCode;
        }
        if (this.selectedColumnCoefficientCode === oldCode) {
          this.selectedColumnCoefficientCode = newCode;
        }
      }

      this.updateCoefficientsTable();
      this.updateChanges();
    });
  }

  /** Replace coefficient/var code in formula headers and all formula line fields that equal oldCode. */
  private renameVarCodeInFormulas(oldCode: string, newCode: string): void {
    for (const formula of this.calculator.formulas ?? []) {
      if (formula.varCode === oldCode) {
        formula.varCode = newCode;
      }
      for (const line of formula.lines ?? []) {
        this.renameCodeInFormulaField(line, 'conditionLeft', oldCode, newCode);
        this.renameCodeInFormulaField(line, 'conditionRight', oldCode, newCode);
        this.renameCodeInFormulaField(line, 'expressionResult', oldCode, newCode);
        this.renameCodeInFormulaField(line, 'expressionLeft', oldCode, newCode);
        this.renameCodeInFormulaField(line, 'expressionRight', oldCode, newCode);
      }
    }
    this.updateFormulasTable();
    this.updateLinesTable();
  }

  private renameCodeInFormulaField(
    line: FormulaLine,
    field: 'conditionLeft' | 'conditionRight' | 'expressionResult' | 'expressionLeft' | 'expressionRight',
    oldCode: string,
    newCode: string
  ): void {
    const val = line[field] as unknown;
    if (typeof val === 'string' && val === oldCode) {
      line[field] = newCode;
      return;
    }
    if (val && typeof val === 'object' && (val as { varCode?: string }).varCode === oldCode) {
      (val as { varCode: string }).varCode = newCode;
    }
  }

  deleteCoefficient(coefficient: CalculatorCoefficient, index: number): void {
    if (confirm('Удалить коэффициент?')) {
      const code = coefficient.varCode;
      this.calculator.coefficients.splice(index, 1);
      if (code) {
        const varIndex = this.calculator.vars.findIndex(v => v.varCode === code);
        if (varIndex !== -1) {
          this.calculator.vars.splice(varIndex, 1);
          this.updateVarsTable();
        }
      }
      this.updateCoefficientsTable();
      this.updateChanges();
    }
  }

  showColumns(coefficient: CalculatorCoefficient, index: number): void {
    this.selectedColumnCoefficientCode = coefficient.varCode;
    this.selectedCoefficientIndex = index;
    this.updateColumnsTable();
  }

  onCoefficientRowClick(coefficient: CalculatorCoefficient): void {
    // Find the index in the full coefficients array
    const index = this.calculator.coefficients.findIndex(c => c.varCode === coefficient.varCode);
    if (index !== -1) {
      // Update columns table
      this.showColumns(coefficient, index);
      // Update data table
      this.showCoefficientData(coefficient);
    }
  }

  updateCoefficientsTable(): void {
    this.filteredCoefficients = (this.calculator.coefficients ?? []).filter(item =>
      !!item && (
        (item.varCode && item.varCode.toLowerCase().includes(this.coefficientsSearchText.toLowerCase())) ||
        (item.varName && item.varName.toLowerCase().includes(this.coefficientsSearchText.toLowerCase()))
      )
    );
    this.updateCoefficientsPagination();

    // Auto-select first coefficient if none is selected and data exists
    if (this.filteredCoefficients.length > 0 && !this.selectedCoefficientCode) {
      const firstCoefficient = this.filteredCoefficients[0];
      this.onCoefficientRowClick(firstCoefficient);
    }
  }

  onCoefficientsPageChange(event: PageEvent): void {
    this.coefficientsPageSize = event.pageSize;
    this.coefficientsPageIndex = event.pageIndex;
    this.updateCoefficientsPagination();
  }

  updateCoefficientsPagination(): void {
    const startIndex = this.coefficientsPageIndex * this.coefficientsPageSize;
    this.paginatedCoefficients = this.filteredCoefficients.slice(startIndex, startIndex + this.coefficientsPageSize);
  }

  // Columns methods
  addColumn(): void {
    const dialogRef = this.dialog.open(ColumnDialogComponent, {
      width: '900px',
      minWidth: '900px',
      data: {
        isNew: true,
        vars: this.calculator.vars,
        conditionOperatorOptions: this.conditionOperatorOptions,
        sortOrderOptions: this.sortOrderOptions,
        usedNrs: (this.calculator.coefficients[this.selectedCoefficientIndex].columns ?? []).map((column) => String(column.nr ?? '').trim())
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        this.calculator.coefficients[this.selectedCoefficientIndex].columns.push(result);
        this.updateColumnsTable();
        this.updateChanges();
      }
    });
  }

  editColumn(column: CoefficientColumn, index: number): void {
    const dialogRef = this.dialog.open(ColumnDialogComponent, {
      width: '900px',
      minWidth: '900px',
      data: {
        column: column,
        isNew: false,
        vars: this.calculator.vars,
        conditionOperatorOptions: this.conditionOperatorOptions,
        sortOrderOptions: this.sortOrderOptions,
        usedNrs: (this.calculator.coefficients[this.selectedCoefficientIndex].columns ?? [])
          .filter((_, columnIndex) => columnIndex !== index)
          .map((item) => String(item.nr ?? '').trim())
      }
    });

    dialogRef.afterClosed().subscribe(result => {
      if (result) {
        this.calculator.coefficients[this.selectedCoefficientIndex].columns[index] = result;
        this.updateColumnsTable();
        this.updateChanges();
      }
    });
  }

  deleteColumn(column: CoefficientColumn, index: number): void {
    if (confirm('Удалить колонку?')) {
      this.calculator.coefficients[this.selectedCoefficientIndex].columns.splice(index, 1);
      this.updateColumnsTable();
      this.updateChanges();
    }
  }

  showSql(): void {
    if (!this.calculator.id || this.selectedCoefficientIndex === -1) {
      this.snackBar.open('Выберите коэффициент', 'Закрыть', { duration: 3000 });
      return;
    }
    const code = this.calculator.coefficients[this.selectedCoefficientIndex].varCode;
    this.calculatorService.getCoefficientSql(this.calculator.id, code).subscribe({
      next: (sql) => {
        this.dialog.open(SqlDialogComponent, {
          width: '700px',
          minWidth: '500px',
          data: { sql }
        });
      },
      error: () => {
        this.snackBar.open('Ошибка загрузки SQL', 'Закрыть', { duration: 3000 });
      }
    });
  }

  updateColumnsTable(): void {
    const coeff = this.calculator.coefficients?.[this.selectedCoefficientIndex];
    if (this.selectedCoefficientIndex === -1 || !coeff) {
      this.filteredColumns = [];
      this.paginatedColumns = [];
      return;
    }

    this.filteredColumns = (coeff.columns ?? []).filter(item =>
      item?.varCode && item.varCode.toLowerCase().includes(this.columnsSearchText.toLowerCase())
    );
    this.updateColumnsPagination();
  }

  onColumnsPageChange(event: PageEvent): void {
    this.columnsPageSize = event.pageSize;
    this.columnsPageIndex = event.pageIndex;
    this.updateColumnsPagination();
  }

  updateColumnsPagination(): void {
    const startIndex = this.columnsPageIndex * this.columnsPageSize;
    this.paginatedColumns = this.filteredColumns.slice(startIndex, startIndex + this.columnsPageSize);
  }

  updateTables(): void {
    this.updateVarsTable();
    this.updateFormulasTable();
    this.updateLinesTable();
    this.updateCoefficientsTable();
    this.updateColumnsTable();
  }

  // Coefficient data methods
  showCoefficientData(coefficient: CalculatorCoefficient): void {
    const columnsOrdered = [...coefficient.columns].sort((a, b) => parseInt(a.nr) - parseInt(b.nr));
    this.coefficientDataColumnsSorted = columnsOrdered;
    this.coefficientDataColumns = [
      ...columnsOrdered.map((_, idx) => `c:${idx}`),
      'r'
    ];
    this.selectedCoefficientCode = coefficient.varCode;
    this.coefficientDataVisible = true;
    // Reset filters and pagination for fresh view
    this.coefficientDataSearchText = '';
    this.coefficientDataPageIndex = 0;

    if (!this.calculator.id) {
      this.snackBar.open('Calculator ID is missing', 'Закрыть', { duration: 3000 });
      return;
    }

    this.calculatorService.getCoefficientData(this.calculator.id, coefficient.varCode).subscribe(rows => {
      this.coefficientDataRows = rows || [];
      this.updateCoefficientDataTable();
    });
  }

  updateCoefficientDataTable(): void {
    const query = this.coefficientDataSearchText.toLowerCase();
    this.filteredCoefficientData = (this.coefficientDataRows || []).filter(row => {
      if (!query) return true;
      const resultMatch = (row.resultValue?.toString() || '').toLowerCase().includes(query);
      const condMatch = (row.conditionValue || []).some(v => (v ?? '').toString().toLowerCase().includes(query));
      return resultMatch || condMatch;
    });
    this.updateCoefficientDataPagination();
  }

  onCoefficientDataPageChange(event: PageEvent): void {
    this.coefficientDataPageSize = event.pageSize;
    this.coefficientDataPageIndex = event.pageIndex;
    this.updateCoefficientDataPagination();
  }

  updateCoefficientDataPagination(): void {
    const startIndex = this.coefficientDataPageIndex * this.coefficientDataPageSize;
    this.paginatedCoefficientData = this.filteredCoefficientData.slice(startIndex, startIndex + this.coefficientDataPageSize);
  }

  getCoefficientDataHeader(colKey: string): string {
    if (colKey === 'r') return 'Coefficient';
    if (colKey.startsWith('c:')) {
      const idx = Number(colKey.substring(2));
      const col = this.coefficientDataColumnsSorted[idx];
      if (!col) return 'Error';
      const varPart = this.getVarDisplayName(col.varCode);
      const opPart = col.conditionOperator ?? '';
      return `${opPart} ${varPart}`.trim();
    }
    return 'Error';
  }

  getCoefficientDataCell(row: CoefficientDataRow, colKey: string): string | number | null {
    if (colKey === 'r') return row.resultValue;
    if (colKey.startsWith('c:')) {
      const idx = Number(colKey.substring(2));
      return row.conditionValue?.[idx] ?? null;
    }
    return null;
  }
  

  exportCoefficientDataCsv(): void {
    const headers: string[] = this.coefficientDataColumns.map(col => this.getCoefficientDataHeader(col));
    const rows: any[][] = [];
    const dataCols = this.coefficientDataColumns;
    for (const row of this.filteredCoefficientData) {
      const rowData = dataCols.map(col => this.getCoefficientDataCell(row, col));
      rows.push(rowData);
    }

    const allData = [headers, ...rows];

    const workbook = XLSX.utils.book_new();
    // Создаем worksheet из данных
    const worksheet: XLSX.WorkSheet = XLSX.utils.aoa_to_sheet(allData);

    XLSX.utils.book_append_sheet(workbook, worksheet, 'Coefficient Data');
    XLSX.writeFile(workbook, `coefficients_${this.selectedCoefficientCode || 'data'}.xlsx`);
    
  }

  importCoefficientDataCsv(): void {
    this.importFromExcel();
    return;
  }


  importFromExcel(): void {
    const headers: string[] = this.coefficientDataColumns.map(col => this.getCoefficientDataHeader(col));

    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.xlsx';
    input.onchange = (event: any) => {
      const file = event.target.files[0];
      if (!file) return;
      const reader = new FileReader();
      reader.onload = (e: any) => {
        const workbook = XLSX.read(e.target.result, { type: 'buffer' });
        const worksheet = workbook.Sheets[workbook.SheetNames[0]];
        const data = XLSX.utils.sheet_to_json(worksheet);

// Конвертируем в двумерный массив
const data1: any[][] = XLSX.utils.sheet_to_json(worksheet, {
  header: 1, // Важно: header: 1 возвращает массив массивов
  defval: true,
  raw: false // Получать форматированные значения
  //dateNF: 'dd.mm.yyyy' // Формат дат
});


// Удаляем первую строку (заголовки)
if (data1.length > 0) {
  data1.shift();
}

// Преобразуем строки в объекты CoefficientDataRow
const rows: CoefficientDataRow[] = data1
  .filter(row => Array.isArray(row) && row.length > 0 && row.some(cell => cell !== undefined && cell !== null && cell !== ''))
  .map((row, idx) => {
    const conditionValue = row.slice(0, row.length - 1);
    const resultValue = row[row.length - 1];
    return {
      id: idx + 1,
      conditionValue: conditionValue,
      resultValue: resultValue
    };
  });

this.coefficientDataRows = rows;


//        this.coefficientDataRows = data as CoefficientDataRow[];
        this.updateCoefficientDataTable();
        this.updateChanges();
      };
      reader.readAsArrayBuffer(file);
    };
    input.click();
  }

  private parseCsvLine(line: string): string[] {
    const result: string[] = [];
    let current = '';
    let inQuotes = false;
    for (let i = 0; i < line.length; i++) {
      const ch = line[i];
      if (inQuotes) {
        if (ch === '"') {
          if (i + 1 < line.length && line[i + 1] === '"') { current += '"'; i++; }
          else { inQuotes = false; }
        } else {
          current += ch;
        }
      } else {
        if (ch === '"') { inQuotes = true; }
        else if (ch === ',') { result.push(current); current = ''; }
        else { current += ch; }
      }
    }
    result.push(current);
    return result.map(s => s.trim());
  }

  saveCoefficientData(): void {
    if (!this.calculator.id || !this.selectedCoefficientCode) return;
    // Use PUT to update full table
    this.calculatorService.updateCoefficientData(this.calculator.id, this.selectedCoefficientCode, this.coefficientDataRows)
      .subscribe(() => this.snackBar.open('Данные коэффициентов сохранены', 'Закрыть', { duration: 2000 }));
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
    const text = (this.calculator.llmText || '').trim();
    if (!text) {
      return;
    }

    const productId = this.calculator.productId || this.route.snapshot.paramMap.get('productId');
    const versionNo = this.calculator.versionNo || this.route.snapshot.paramMap.get('versionNo');
    const packageNo = this.calculator.packageNo || this.route.snapshot.paramMap.get('packageNo');

    if (!productId || !versionNo || !packageNo) {
      this.snackBar.open('Не удалось определить параметры калькулятора', 'Закрыть', { duration: 3000 });
      return;
    }

    this.askingLlm = true;
    this.llmService
      .assistCalculator(+productId, +versionNo, packageNo, this.calculator)
      .subscribe({
        next: (response) => this.applyLlmResponse(response),
        error: (err) => {
          this.askingLlm = false;
          this.snackBar.open(resolveLlmErrorMessage(err), 'Закрыть', { duration: 5000 });
        },
      });
  }

  private applyLlmResponse(response: LlmCalculatorAssistResponse): void {
    this.askingLlm = false;
    if (!response.success) {
      const msg = response.message || 'LLM вернул ошибку';
      this.snackBar.open(msg, 'Закрыть', { duration: 4000 });
      return;
    }

    if (!response.calculator) {
      this.snackBar.open('В ответе нет обновлённого калькулятора', 'Закрыть', { duration: 3000 });
      return;
    }

    this.calculator = this.normalizeCalculator(response.calculator);
    this.hasChanges = true;
    this.syncSelectionAfterCalculatorReplace();
    this.updateTables();
    this.updateLinesTable();
    this.snackBar.open('Калькулятор обновлён, сохраните изменения', 'Закрыть', { duration: 2500 });
  }

  private normalizeCalculator(calculator: Calculator): Calculator {
    return {
      ...calculator,
      productId: calculator.productId != null ? String(calculator.productId) : this.calculator.productId,
      versionNo: calculator.versionNo != null ? String(calculator.versionNo) : this.calculator.versionNo,
      packageNo: calculator.packageNo ?? this.calculator.packageNo,
      id: calculator.id != null ? String(calculator.id) : this.calculator.id,
      vars: (calculator.vars ?? []).filter((v): v is CalculatorVar => !!v),
      formulas: (calculator.formulas ?? []).filter((f): f is CalculatorFormula => !!f).map((formula) => ({
        ...formula,
        lines: (formula.lines ?? []).filter((l): l is FormulaLine => !!l).map((line) => ({
          ...line,
          nr: line.nr != null ? String(line.nr) : '',
        })),
      })),
      coefficients: (calculator.coefficients ?? []).filter((c): c is CalculatorCoefficient => !!c).map((coefficient) => ({
        ...coefficient,
        columns: (coefficient.columns ?? []).filter((col): col is CoefficientColumn => !!col).map((column) => ({
          ...column,
          nr: column.nr != null ? String(column.nr) : '',
        })),
      })),
    };
  }

  /** После LLM/save индекс выбранного коэффициента/формулы может указывать мимо массива. */
  private syncSelectionAfterCalculatorReplace(): void {
    const formulas = this.calculator.formulas ?? [];
    if (this.selectedFormulaIndex >= formulas.length) {
      this.selectedFormulaIndex = formulas.length > 0 ? 0 : -1;
    } else if (this.selectedFormulaIndex < 0 && formulas.length > 0) {
      this.selectedFormulaIndex = 0;
    }

    const coefficients = this.calculator.coefficients ?? [];
    const selectedCode = this.selectedColumnCoefficientCode || this.selectedCoefficientCode;
    let nextIndex = selectedCode
      ? coefficients.findIndex((c) => c?.varCode === selectedCode)
      : this.selectedCoefficientIndex;

    if (nextIndex < 0 || nextIndex >= coefficients.length) {
      nextIndex = coefficients.length > 0 ? 0 : -1;
    }

    if (nextIndex >= 0) {
      const coeff = coefficients[nextIndex];
      this.selectedCoefficientIndex = nextIndex;
      this.selectedColumnCoefficientCode = coeff.varCode ?? null;
      this.selectedCoefficientCode = coeff.varCode ?? null;
    } else {
      this.selectedCoefficientIndex = -1;
      this.selectedColumnCoefficientCode = null;
      this.selectedCoefficientCode = null;
      this.coefficientDataVisible = false;
      this.paginatedColumns = [];
      this.filteredColumns = [];
    }
  }

}
