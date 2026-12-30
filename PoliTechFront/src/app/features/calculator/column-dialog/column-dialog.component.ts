import { Component, Inject } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { MatDialogModule, MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { CoefficientColumn, CalculatorVar } from '../../../shared/services/calculator.service';

@Component({
    selector: 'app-column-dialog',
    imports: [
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule
],
    template: `
    <h2 mat-dialog-title>{{ data.isNew ? 'Добавить колонку' : 'Редактировать колонку' }}</h2>
    <mat-dialog-content>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Колонка №</mat-label>
          <input matInput [(ngModel)]="column.nr" required placeholder="1">
          @if (nrTaken) {
            <mat-hint>Номер колонки должен быть уникальным</mat-hint>
          }
        </mat-form-field>
    
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Оператор условия</mat-label>
          <mat-select [(ngModel)]="column.conditionOperator" required>
            @for (option of operatorOptions; track option) {
              <mat-option [value]="option">
                {{ option }}
              </mat-option>
            }
          </mat-select>
        </mat-form-field>
    
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Код переменной</mat-label>
          <mat-select [(ngModel)]="column.varCode" required (ngModelChange)="onVarCodeChange($event)">
            @for (varItem of data.vars; track varItem) {
              <mat-option [value]="varItem.varCode">
                {{ varItem.varCode }} - {{ varItem.varName }}
              </mat-option>
            }
          </mat-select>
        </mat-form-field>
    
      </div>
    
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Тип данных</mat-label>
          <mat-select [(ngModel)]="column.varDataType" required (ngModelChange)="onDataTypeChange($event)">
            <mat-option value="STRING">STRING</mat-option>
            <mat-option value="NUMBER">NUMBER</mat-option>
            <mat-option value="ARRAY_STRING">ARRAY_STRING</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Порядок сортировки</mat-label>
          <mat-select [(ngModel)]="column.sortOrder" required>
            @for (option of data.sortOrderOptions; track option) {
              <mat-option [value]="option">
                {{ option }}
              </mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close>Отмена</button>
      <button mat-flat-button color="primary" [mat-dialog-close]="column" [disabled]="!isValid()">
        {{ data.isNew ? 'Добавить' : 'Сохранить' }}
      </button>
    </mat-dialog-actions>
    `,
    styles: [`
    .form-row {
      display: grid;
      grid-template-columns: 1fr 1fr 2fr;
      gap: 16px;
      margin-bottom: 16px;
      margin-top: 16px;
    }
    .form-field {
      width: 100%;
    }
    mat-dialog-content {
      min-width: 600px;
    }
  `]
})
export class ColumnDialogComponent {
  column: CoefficientColumn;

  constructor(
    @Inject(MAT_DIALOG_DATA) public data: { 
      column?: CoefficientColumn; 
      isNew: boolean;
      vars: CalculatorVar[];
      conditionOperatorOptions: string[];
      sortOrderOptions: string[];
      usedNrs?: string[];
    },
    public dialogRef: MatDialogRef<ColumnDialogComponent>
  ) {
    this.column = data.column ? { ...data.column } : {
      varCode: '',
      varDataType: '',
      nr: '',
      conditionOperator: '',
      sortOrder: ''
    };
  }

  get operatorOptions(): string[] {
    if ((this.column.varDataType ?? '').toUpperCase() === 'ARRAY_STRING') {
      return ['IN'];
    }
    return this.data.conditionOperatorOptions || [];
  }

  onVarCodeChange(varCode: string): void {
    const selected = (this.data.vars || []).find((item) => item.varCode === varCode);
    if (selected?.varDataType) {
      this.onDataTypeChange(selected.varDataType);
      this.column.varDataType = selected.varDataType;
    }
  }

  onDataTypeChange(varDataType: string): void {
    if ((varDataType ?? '').toUpperCase() === 'ARRAY_STRING') {
      this.column.conditionOperator = 'IN';
    } else if (this.column.conditionOperator === 'IN') {
      this.column.conditionOperator = '';
    }
  }

  get nrTaken(): boolean {
    const nr = String(this.column.nr ?? '').trim();
    return !!nr && (this.data.usedNrs ?? []).some((used) => used === nr || Number(used) === Number(nr));
  }

  isValid(): boolean {
    const arrayType = (this.column.varDataType ?? '').toUpperCase() === 'ARRAY_STRING';
    if (arrayType && this.column.conditionOperator !== 'IN') {
      return false;
    }
    return !this.nrTaken && !!(this.column.nr && this.column.varCode && this.column.varDataType && 
              this.column.conditionOperator && this.column.sortOrder);
  }
}
