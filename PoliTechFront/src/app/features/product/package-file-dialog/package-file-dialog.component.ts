import { Component, Inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatDialogRef, MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';
import { BusinessLineFile } from '../../../shared/services/business-line-edit.service';

export interface PackageFileDialogResult {
  fileCode: string;
  fileName: string;
  fileNr: number;
  fileRenderType: string;
  width: number | null;
  coor_x: number | null;
  coor_y: number | null;
  page: string;
  file: File | null;
}

@Component({
  selector: 'app-package-file-dialog',
  imports: [
    FormsModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MatButtonModule
  ],
  template: `
    <h2 mat-dialog-title style="color: #495057; font-size: 18px; font-weight: 600;">{{ data.isNew === false ? 'Редактировать файл ПФ' : 'Добавить файл ПФ' }}</h2>
    <mat-dialog-content style="padding-top: 20px;">
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Тип ПФ (из LOB)</mat-label>
          <mat-select [(ngModel)]="fileCode" required (selectionChange)="onTypeChange()">
            @for (t of data.lobFiles; track t.fileCode) {
              <mat-option [value]="t.fileCode">{{ t.fileCode }} — {{ t.fileName }}</mat-option>
            }
            @if (fileCode && !hasLobFile(fileCode)) {
              <mat-option [value]="fileCode">{{ fileCode }} — {{ fileName || fileCode }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Порядковый номер</mat-label>
          <input matInput type="number" min="1" [(ngModel)]="fileNr" required>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Тип рендера</mat-label>
          <mat-select [(ngModel)]="fileRenderType" required>
            @for (t of data.renderTypes; track t.code) {
              <mat-option [value]="t.code">{{ t.code }} — {{ t.name }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Ширина</mat-label>
          <input matInput type="number" [(ngModel)]="width">
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Координата X</mat-label>
          <input matInput type="number" [(ngModel)]="coorX">
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Координата Y</mat-label>
          <input matInput type="number" [(ngModel)]="coorY">
        </mat-form-field>
      </div>
      <div class="form-row">
        <mat-form-field class="form-field" appearance="outline">
          <mat-label>Страница</mat-label>
          <mat-select [(ngModel)]="page" required>
            <mat-option value="NONE">NONE</mat-option>
            <mat-option value="LAST">LAST</mat-option>
            <mat-option value="FIRST">FIRST</mat-option>
            <mat-option value="ALL">ALL</mat-option>
          </mat-select>
        </mat-form-field>
      </div>
      <div class="form-row">
        <label class="file-label">Файл PDF (необязательно)</label>
        <input type="file" accept=".pdf,application/pdf" (change)="onFileSelected($event)" />
        @if (selectedFile) {
          <div class="file-name">{{ selectedFile.name }}</div>
        } @else if (data.file?.fileName) {
          <div class="file-name">{{ data.file?.fileName }}</div>
        }
      </div>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-stroked-button mat-dialog-close>Отмена</button>
      <button mat-flat-button color="primary" [disabled]="!isValid()" (click)="submit()">{{ data.isNew === false ? 'Сохранить' : 'Добавить' }}</button>
    </mat-dialog-actions>
  `,
  styles: [`
    .form-row {
      display: grid;
      gap: 8px;
      margin-bottom: 16px;
    }
    .form-field { width: 100%; }
    .file-label { font-size: 12px; color: rgba(0,0,0,.6); }
    .file-name { font-size: 13px; margin-top: 4px; }
    mat-dialog-content { min-width: 420px; }
  `]
})
export class PackageFileDialogComponent {
  fileCode = '';
  fileName = '';
  fileNr = 1;
  fileRenderType = 'FORM';
  width: number | null = null;
  coorX: number | null = null;
  coorY: number | null = null;
  page = 'NONE';
  selectedFile: File | null = null;

  constructor(
    public dialogRef: MatDialogRef<PackageFileDialogComponent, PackageFileDialogResult>,
    @Inject(MAT_DIALOG_DATA) public data: {
      lobFiles: BusinessLineFile[];
      renderTypes: Array<{ code: string; name: string }>;
      existingKeys: Array<{ fileCode: string; fileNr: number }>;
      isNew?: boolean;
      file?: {
        fileCode: string;
        fileName: string;
        fileNr?: number;
        fileRenderType?: string;
        width?: number | null;
        coor_x?: number | null;
        coor_y?: number | null;
        page?: string;
      };
    }
  ) {
    if (data.file) {
      this.fileCode = data.file.fileCode || '';
      this.fileName = data.file.fileName || data.file.fileCode || '';
      this.fileNr = data.file.fileNr ?? 1;
      this.fileRenderType = data.file.fileRenderType || 'FORM';
      this.width = data.file.width ?? null;
      this.coorX = data.file.coor_x ?? null;
      this.coorY = data.file.coor_y ?? null;
      this.page = data.file.page || 'NONE';
    } else if (data.lobFiles?.length === 1) {
      this.fileCode = data.lobFiles[0].fileCode;
      this.fileName = data.lobFiles[0].fileName || data.lobFiles[0].fileCode;
    }
    if (!data.file && data.renderTypes?.length) {
      const form = data.renderTypes.find(t => t.code === 'FORM');
      this.fileRenderType = form?.code || data.renderTypes[0].code;
    }
  }

  hasLobFile(fileCode: string): boolean {
    return (this.data.lobFiles || []).some(f => f.fileCode === fileCode);
  }

  onTypeChange(): void {
    const t = this.data.lobFiles.find(f => f.fileCode === this.fileCode);
    this.fileName = t?.fileName || this.fileCode;
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile = input.files?.[0] ?? null;
  }

  isValid(): boolean {
    if (!this.fileCode || !this.fileNr || this.fileNr < 1 || !this.fileRenderType || !this.page) {
      return false;
    }
    const duplicate = (this.data.existingKeys || []).some(
      k => k.fileCode === this.fileCode && k.fileNr === this.fileNr
    );
    return !duplicate;
  }

  private toIntOrNull(value: unknown): number | null {
    if (value === '' || value == null) {
      return null;
    }
    const n = Number(value);
    return Number.isFinite(n) ? Math.trunc(n) : null;
  }

  submit(): void {
    if (!this.isValid()) {
      return;
    }
    this.dialogRef.close({
      fileCode: this.fileCode,
      fileName: this.fileName || this.fileCode,
      fileNr: this.fileNr,
      fileRenderType: this.fileRenderType,
      width: this.toIntOrNull(this.width),
      coor_x: this.toIntOrNull(this.coorX),
      coor_y: this.toIntOrNull(this.coorY),
      page: this.page,
      file: this.selectedFile
    });
  }
}
