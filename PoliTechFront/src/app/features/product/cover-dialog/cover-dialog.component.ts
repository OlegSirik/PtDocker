import { Component, Inject } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { MatDialogRef, MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatButtonModule } from '@angular/material/button';
import { Cover } from '../../../shared/services/product.service';

@Component({
    selector: 'app-cover-dialog',
    imports: [
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatCheckboxModule,
    MatButtonModule
],
    template: `
    <h2 mat-dialog-title style="color: #495057; font-size: 18px; font-weight: 600;">{{ data.isNew ? 'Добавить покрытие' : 'Редактировать покрытие' }}</h2>
    <mat-dialog-content style="padding-top: 20px;">
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Код покрытия</mat-label>
          <mat-select [(ngModel)]="cover.code" required>
            @for (option of data.coverCodeOptions; track option) {
              <mat-option [value]="option">
                {{ option }}
              </mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-checkbox [(ngModel)]="cover.isMandatory" class="checkbox-field">
          Обязательное
        </mat-checkbox>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Период ожидания</mat-label>
          <input matInput [(ngModel)]="cover.waitingPeriod">
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Срок покрытия</mat-label>
          <input matInput [(ngModel)]="cover.coverageTerm">
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Страховая сумма</mat-label>
          <mat-select [(ngModel)]="cover.sumInsuredMode">
            <mat-option value="NONE">Пакетная формула</mat-option>
            <mat-option value="CALCULATED">Расчетное</mat-option>
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Премия</mat-label>
          <mat-select [(ngModel)]="cover.premiumMode">
            <mat-option value="NONE">Пакетная формула</mat-option>
            <mat-option value="CALCULATED">Расчетное</mat-option>
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Франшиза</mat-label>
          <mat-select [(ngModel)]="cover.deductibleMode">
            <mat-option value="NONE">нет</mat-option>
            <mat-option value="OPTIONAL">есть необязательная</mat-option>
            <mat-option value="MANDATORY">есть обязательная</mat-option>
          </mat-select>
        </mat-form-field>
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close>Отмена</button>
      <button mat-flat-button color="primary" [mat-dialog-close]="cover" [disabled]="!isValid()">
        {{ data.isNew ? 'Добавить' : 'Сохранить' }}
      </button>
    </mat-dialog-actions>
    `,
    styles: [`
    .form-row {
      display: grid;
      grid-template-columns: 1fr;
      gap: 16px;
      margin-bottom: 16px;
      align-items: center;
      width: 100%;
      justify-items: start;
    }
    .checkbox-field {
      width: 100%;
    }
    .form-field {
      width: 100%;
    }
    mat-dialog-content {
      min-width: 500px;
    }
  `]
})
export class CoverDialogComponent {
  cover: Cover;

  constructor(
    public dialogRef: MatDialogRef<CoverDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data: {
      cover?: Cover;
      isNew: boolean;
      coverCodeOptions: string[];
    }
  ) {
    this.cover = data.cover ? {
      ...data.cover,
      sumInsuredMode: data.cover.sumInsuredMode || 'NONE',
      premiumMode: data.cover.premiumMode || 'NONE',
      deductibleMode: data.cover.deductibleMode || 'NONE'
    } : {
      code: '',
      isMandatory: true,
      waitingPeriod: '',
      coverageTerm: '',
      sumInsuredMode: 'NONE',
      premiumMode: 'NONE',
      deductibleMode: 'NONE',
      deductibles: []
    };
    delete (this.cover as Cover & { isDeductibleMandatory?: boolean }).isDeductibleMandatory;
  }

  isValid(): boolean {
    return !!(this.cover.code);
  }
}
