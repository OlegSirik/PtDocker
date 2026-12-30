import { Component, Inject, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import type { LobExtensionAttributeRequest } from '../../../shared/services/business-line-edit.service';
import { RefDict, RefDictsService } from '../../../shared/services/api/refdicts.service';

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
          <mat-option value="ARRAY_STRING">ARRAY_STRING</mat-option>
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
        <mat-select [(ngModel)]="varList" name="varList">
          <mat-option value="">—</mat-option>
          @for (dict of dicts; track dict.code) {
            <mat-option [value]="dict.code">{{ dict.name }}</mat-option>
          }
        </mat-select>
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
export class ExtensionAttrDialogComponent implements OnInit {
  private refDictsService = inject(RefDictsService);

  code = '';
  varName = '';
  varDataType: 'STRING' | 'NUMBER' | 'ARRAY_STRING' = 'STRING';
  varList = '';
  format = '';
  example = '';
  dicts: RefDict[] = [];

  constructor(
    private dialogRef: MatDialogRef<ExtensionAttrDialogComponent, LobExtensionAttributeRequest>,
    @Inject(MAT_DIALOG_DATA) public data: ExtensionAttrDialogData,
  ) {}

  ngOnInit(): void {
    this.refDictsService.listDicts().subscribe({
      next: (dicts) => {
        this.dicts = dicts ?? [];
      },
      error: () => {
        this.dicts = [];
      },
    });
  }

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
