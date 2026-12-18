import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { DomSanitizer, SafeUrl } from '@angular/platform-browser';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Observable } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatIconModule } from '@angular/material/icon';
import { MatSelectModule } from '@angular/material/select';
import { MatOptionModule } from '@angular/material/core';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { AuthService } from '../../shared/services/auth.service';
import { InsCompanyService, InsuranceCompanyDto } from '../../shared/services/api/ins-company.service';
import { FilesService } from '../../shared/services/api/files.service';

@Component({
  selector: 'app-ins-company-edit',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatCardModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatIconModule,
    MatSelectModule,
    MatOptionModule,
    MatSnackBarModule,
  ],
  templateUrl: './ins-company-edit.component.html',
  styleUrls: ['./ins-company-edit.component.scss'],
})
export class InsCompanyEditComponent implements OnInit, OnDestroy {
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private insCompanyService = inject(InsCompanyService);
  private filesService = inject(FilesService);
  private snack = inject(MatSnackBar);
  private authService = inject(AuthService);
  private sanitizer = inject(DomSanitizer);

  /** Выбранный файл печати: в pt_files попадает при сохранении карточки. */
  private pendingStampFile: File | null = null;
  private stampObjectUrl: string | null = null;
  stampPreviewUrl: SafeUrl | null = null;

  company: InsuranceCompanyDto = {
    code: '',
    name: '',
    status: 'ACTIVE',
    contractText: '',
    contractRepresentative: '',
  };
  isNewRecord = true;
  loading = false;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isNewRecord = false;
      this.loading = true;
      this.insCompanyService.getById(id).subscribe({
        next: (c) => {
          this.company = { ...c };
          this.loading = false;
          this.loadStampPreview(c.stampFileId);
        },
        error: () => {
          this.snack.open('Ошибка при загрузке страховой компании', 'OK', { duration: 2500 });
          this.loading = false;
          this.goBack();
        },
      });
    }
  }

  save(): void {
    if (!this.company.code?.trim()) {
      this.snack.open('Введите код', 'OK', { duration: 2000 });
      return;
    }
    if (!this.company.name?.trim()) {
      this.snack.open('Введите название', 'OK', { duration: 2000 });
      return;
    }
    if (!this.isNewRecord && this.company.id == null) {
      this.snack.open('ID не найден', 'OK', { duration: 2000 });
      return;
    }

    this.company.stampFileId = this.toIntOrNull(this.company.stampFileId);

    this.loading = true;
    const saveCompany = (): Observable<InsuranceCompanyDto> => {
      if (this.isNewRecord) {
        return this.insCompanyService.create(this.company);
      }
      return this.insCompanyService.update(this.company.id!, this.company);
    };

    const request$ = this.pendingStampFile
      ? this.filesService.uploadFile(this.pendingStampFile).pipe(
          switchMap((response) => {
            const fileId = Number(response.id);
            if (!Number.isFinite(fileId)) {
              throw new Error('Файл сохранён без id');
            }
            this.company.stampFileId = fileId;
            this.pendingStampFile = null;
            return saveCompany();
          })
        )
      : saveCompany();

    request$.subscribe({
      next: () => {
        this.snack.open('Сохранено', 'OK', { duration: 2000 });
        this.goBack();
      },
      error: () => {
        this.snack.open(this.isNewRecord ? 'Ошибка при создании' : 'Ошибка при сохранении', 'OK', { duration: 2500 });
        this.loading = false;
      },
    });
  }

  onStampSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    if (!file.type.startsWith('image/')) {
      this.snack.open('Выберите изображение', 'OK', { duration: 2000 });
      return;
    }
    this.pendingStampFile = file;
    this.setStampPreview(URL.createObjectURL(file));
  }

  ngOnDestroy(): void {
    this.clearStampPreview();
  }

  private loadStampPreview(fileId: number | null | undefined): void {
    if (fileId == null) {
      return;
    }
    this.filesService.downloadFile(fileId).subscribe({
      next: ({ blob }) => {
        this.setStampPreview(URL.createObjectURL(blob));
      },
      error: () => {
        this.snack.open('Не удалось загрузить печать', 'OK', { duration: 2500 });
      },
    });
  }

  private setStampPreview(url: string): void {
    this.clearStampPreview();
    this.stampObjectUrl = url;
    this.stampPreviewUrl = this.sanitizer.bypassSecurityTrustUrl(url);
  }

  private clearStampPreview(): void {
    if (this.stampObjectUrl) {
      URL.revokeObjectURL(this.stampObjectUrl);
      this.stampObjectUrl = null;
    }
    this.stampPreviewUrl = null;
  }

  private toIntOrNull(value: unknown): number | null {
    if (value === '' || value == null) {
      return null;
    }
    const n = Number(value);
    return Number.isFinite(n) ? Math.trunc(n) : null;
  }

  goBack(): void {
    this.router.navigate(['/', this.authService.tenant, 'products']);
  }
}
