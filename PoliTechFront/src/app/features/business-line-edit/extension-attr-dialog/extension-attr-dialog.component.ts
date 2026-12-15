import { Component, Inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import type { LobExtensionAttributeRequest } from '../../../shared/services/business-line-edit.service';

export interface ExtensionAttrDialogData {
  parent: 'POLICY' | 'INSOBJECT';
  parentLabel: string;
}

const CODE_PATTERN = /^[a-z][a-zA-Z0-9]*$/;

@Component({
  selector: 'app-extension-attr-dialog',
  standalone: true,
  imports: [
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>Новый параметр — {{ data.parentLabel }}</h2>
    <mat-dialog-content class="dialog-body">
      <mat-form-field appearance="outline" class="full">
        <mat-label>Код (camelCase)</mat-label>
        <input matInput [(ngModel)]="code" name="code" autocomplete="off" />
        <mat-hint>латиница и цифры, первый символ lowercase</mat-hint>
      </mat-form-field>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Название</mat-label>
        <input matInput [(ngModel)]="varName" name="varName" />
      </mat-form-field>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Тип данных</mat-label>
        <mat-select [(ngModel)]="varDataType" name="varDataType">
          <mat-option value="STRING">STRING</mat-option>
          <mat-option value="NUMBER">NUMBER</mat-option>
        </mat-select>
      </mat-form-field>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Формат</mat-label>
        <input matInput [(ngModel)]="format" name="format" maxlength="100" />
        <mat-hint>&#64;email или регулярное выражение</mat-hint>
      </mat-form-field>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Пример</mat-label>
        <input matInput [(ngModel)]="example" name="example" maxlength="100" />
      </mat-form-field>
      <mat-form-field appearance="outline" class="full">
        <mat-label>Список (varList)</mat-label>
        <input matInput [(ngModel)]="varList" name="varList" />
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close type="button">Отмена</button>
      <button mat-flat-button color="primary" type="button" [disabled]="!isValid()" (click)="save()">
        Добавить
      </button>
    </mat-dialog-actions>
  `,
  styles: [
    `
      .dialog-body {
        display: flex;
        flex-direction: column;
        min-width: 360px;
        padding-top: 8px;
      }
      .full {
        width: 100%;
      }
    `,
  ],
})
export class ExtensionAttrDialogComponent {
  code = '';
  varName = '';
  varDataType: 'STRING' | 'NUMBER' = 'STRING';
  varList = '';
  format = '';
  example = '';

  constructor(
    private dialogRef: MatDialogRef<ExtensionAttrDialogComponent, LobExtensionAttributeRequest>,
    @Inject(MAT_DIALOG_DATA) public data: ExtensionAttrDialogData,
  ) {}

  isValid(): boolean {
    return CODE_PATTERN.test(this.code.trim()) && this.varName.trim().length > 0;
  }

  save(): void {
    if (!this.isValid()) return;
    const body: LobExtensionAttributeRequest = {
      parent: this.data.parent,
      code: this.code.trim(),
      varName: this.varName.trim(),
      varDataType: this.varDataType,
      varList: this.varList.trim() || null,
      format: this.format.trim() || null,
      example: this.example.trim() || null,
    };
    this.dialogRef.close(body);
  }
}
