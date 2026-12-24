import { Component, Inject, OnInit, ViewChild, inject } from '@angular/core';
import { CommonModule, JsonPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import {
  MAT_DIALOG_DATA,
  MatDialog,
  MatDialogModule,
} from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { concat, from, of } from 'rxjs';
import { catchError, concatMap, map, toArray } from 'rxjs/operators';
import {
  TreeTableComponent,
  type TreeTableChildCreatePayload,
} from '../../../shared/components/tree-table';
import { isObjectVarTypeRow, type TreeTableSourceRow } from '../../../shared/models/tree-table.models';
import {
  VarsService,
  type ContractModel,
  type ContractSchemaExport,
  type LobVar,
} from '../../../shared/services/vars.service';
import { AuthService } from '../../../shared/services/auth.service';
import { TOOLBAR_ROLE } from '../../../shared/components/toolbar/toolbar.component';
import {
  LlmService,
  type LlmAssistResponse,
  type LlmSchemaAttributeDraft,
  type LlmSchemaDraft,
  type LlmSchemaRefDictDraft,
} from '../../../shared/services/api/llm.service';
import { RefDictsService } from '../../../shared/services/api/refdicts.service';
import { TenantLlmConfigService } from '../../../shared/services/api/tenant-llm-config.service';
import { resolveLlmErrorMessage } from '../../../shared/utils/llm-error.util';

@Component({
  selector: 'app-contract-schema',
  standalone: true,
  imports: [
    CommonModule,
    FormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    MatSlideToggleModule,
    MatSnackBarModule,
    MatTooltipModule,
    TreeTableComponent,
  ],
  templateUrl: './contract-schema.component.html',
  styleUrl: './contract-schema.component.scss',
})
export class ContractSchemaComponent implements OnInit {
  private readonly varsService = inject(VarsService);
  private readonly authService = inject(AuthService);
  private readonly snack = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);
  private readonly llmService = inject(LlmService);
  private readonly refDictsService = inject(RefDictsService);
  private readonly tenantLlmConfigService = inject(TenantLlmConfigService);

  @ViewChild('schemaTreeTable') schemaTreeTable?: TreeTableComponent;

  readonly isObjectVarTypeRow = isObjectVarTypeRow;
  readonly treeTableDisplayedColumns = ['name', 'code', 'actions'];

  models: ContractModel[] = [];
  selectedModelCode: string | null = null;
  treeTableData: TreeTableSourceRow[] = [];
  showDeletedSchemaTree = false;
  loadingModels = false;
  loadingTree = false;
  generatingExample = false;
  exportingSchema = false;
  importingSchema = false;
  pushingSchema = false;

  llmReady = true;
  llmText = '';
  askingLlm = false;
  applyingLlm = false;
  llmDraft: LlmSchemaAttributeDraft[] = [];
  llmRefdicts: LlmSchemaRefDictDraft[] = [];
  llmWarnings: string[] = [];
  /** Карта AI-агента (скрыта по умолчанию; повторный клик гасит). */
  showLlmAgentCard = false;

  ngOnInit(): void {
    if (
      !this.authService.hasRole(TOOLBAR_ROLE.PRODUCT_ADMIN) &&
      !this.authService.hasRole(TOOLBAR_ROLE.SYS_ADMIN)
    ) {
      this.router.navigate(['/', this.authService.tenant, 'forbidden']);
      return;
    }
    this.loadLlmStatus();
    this.loadModels();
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

  loadModels(): void {
    this.loadingModels = true;
    this.varsService.listContractModels().subscribe({
      next: (list) => {
        this.models = list ?? [];
        this.loadingModels = false;
        if (this.models.length > 0) {
          this.selectedModelCode = this.models[0].code;
          this.loadTree();
        } else {
          this.selectedModelCode = null;
          this.treeTableData = [];
        }
      },
      error: (err) => {
        this.loadingModels = false;
        this.snack.open(err?.error?.message ?? 'Не удалось загрузить модели договора', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  onModelChange(): void {
    this.clearLlmDraft();
    this.loadTree();
  }

  pushSchemaToLobs(): void {
    if (this.pushingSchema) {
      return;
    }
    if (!window.confirm('Протолкнуть схему во все активные LOB тенанта?')) {
      return;
    }
    this.pushingSchema = true;
    this.varsService.push2Lobs().subscribe({
      next: (res) => {
        this.pushingSchema = false;
        this.snack.open(`Схема протолкнута в LOB: ${res?.updated ?? 0}`, 'OK', { duration: 3000 });
      },
      error: (err) => {
        this.pushingSchema = false;
        this.snack.open(err?.error?.message ?? 'Не удалось протолкнуть схему в LOB', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  exportSchemaToFile(): void {
    if (!this.selectedModelCode || this.exportingSchema) {
      return;
    }
    this.exportingSchema = true;
    this.varsService.exportContractSchema(this.selectedModelCode).subscribe({
      next: (data) => {
        this.exportingSchema = false;
        const dataStr = JSON.stringify(data, null, 2);
        const blob = new Blob([dataStr], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.download = `contract-schema_${data.code || this.selectedModelCode}_${Date.now()}.json`;
        link.click();
        URL.revokeObjectURL(url);
        this.snack.open('Модель договора сохранена в JSON', 'OK', { duration: 2500 });
      },
      error: (err) => {
        this.exportingSchema = false;
        this.snack.open(err?.error?.message ?? 'Не удалось выгрузить модель', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  importSchemaFromFile(): void {
    if (this.importingSchema) {
      return;
    }
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = '.json,application/json';
    input.onchange = () => {
      const file = input.files?.[0];
      if (!file) {
        return;
      }
      const reader = new FileReader();
      reader.onload = () => {
        try {
          const parsed = JSON.parse(String(reader.result)) as ContractSchemaExport;
          if (!parsed?.code || !Array.isArray(parsed.attributes)) {
            this.snack.open(
              'Неверный формат JSON: нужны code и attributes[] (дерево с children)',
              'OK',
              { duration: 4000 },
            );
            return;
          }
          const replaceMsg =
            `Заменить схему «${parsed.code}» содержимым файла?\n` +
            'Текущие атрибуты модели будут удалены и загружены заново.';
          if (!window.confirm(replaceMsg)) {
            return;
          }
          this.importingSchema = true;
          this.varsService.importContractSchema(parsed).subscribe({
            next: (saved) => {
              this.importingSchema = false;
              this.clearLlmDraft();
              this.snack.open(`Модель «${saved.code}» загружена`, 'OK', { duration: 3000 });
              this.loadModelsAfterImport(saved.code);
            },
            error: (err) => {
              this.importingSchema = false;
              this.snack.open(err?.error?.message ?? 'Не удалось загрузить модель', 'OK', {
                duration: 5000,
              });
            },
          });
        } catch {
          this.snack.open('Ошибка разбора JSON файла', 'OK', { duration: 3000 });
        }
      };
      reader.readAsText(file);
    };
    input.click();
  }

  private loadModelsAfterImport(selectCode: string): void {
    this.loadingModels = true;
    this.varsService.listContractModels().subscribe({
      next: (list) => {
        this.models = list ?? [];
        this.loadingModels = false;
        this.selectedModelCode = selectCode;
        this.loadTree();
      },
      error: (err) => {
        this.loadingModels = false;
        this.snack.open(err?.error?.message ?? 'Не удалось обновить список моделей', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  askLlm(): void {
    const text = (this.llmText || '').trim();
    if (!text || !this.selectedModelCode || this.askingLlm) {
      return;
    }
    this.askingLlm = true;
    this.llmDraft = [];
    this.llmRefdicts = [];
    this.llmWarnings = [];
    this.llmService.assistSchema(this.selectedModelCode, text).subscribe({
      next: (response) => this.onLlmAssistResponse(response),
      error: (err) => {
        this.askingLlm = false;
        this.snack.open(resolveLlmErrorMessage(err), 'OK', { duration: 5000 });
      },
    });
  }

  clearLlmDraft(): void {
    this.llmDraft = [];
    this.llmRefdicts = [];
    this.llmWarnings = [];
  }

  applyLlmDraft(): void {
    if (
      !this.selectedModelCode ||
      (this.llmDraft.length === 0 && this.llmRefdicts.length === 0) ||
      this.applyingLlm
    ) {
      return;
    }
    const contractCode = this.selectedModelCode;
    const ordered = this.orderSchemaDraft(this.llmDraft);
    const knownNodes: { id: number; varPath: string }[] = [];
    for (const row of this.treeTableData) {
      if (row.id) {
        knownNodes.push({ id: row.id, varPath: (row.varPath || '').trim() });
      }
    }

    this.applyingLlm = true;
    const refdictOps$ = from(this.llmRefdicts).pipe(
      concatMap((dict) => this.applyOneRefdict(dict)),
      toArray(),
    );
    const attrOps$ = from(ordered).pipe(
      concatMap((attr) => {
        const body = this.draftToLobVar(attr, knownNodes);
        return this.varsService.createAttribute(contractCode, body).pipe(
          map((saved) => {
            if (saved?.id) {
              knownNodes.push({
                id: saved.id,
                varPath: (saved.varPath || attr.varPath || '').trim(),
              });
            }
            return { ok: true as const, kind: 'attr' as const, code: attr.varCode };
          }),
          catchError((err) =>
            of({
              ok: false as const,
              kind: 'attr' as const,
              code: attr.varCode,
              message: err?.error?.message ?? 'Ошибка создания атрибута',
            }),
          ),
        );
      }),
      toArray(),
    );

    concat(refdictOps$, attrOps$)
      .pipe(toArray())
      .subscribe({
        next: (batches) => {
          this.applyingLlm = false;
          const results = batches.flat();
          const failed = results.filter((r) => !r.ok);
          const okAttrs = results.filter((r) => r.ok && r.kind === 'attr').length;
          const okDicts = results.filter((r) => r.ok && r.kind === 'refdict').length;
          if (failed.length === 0) {
            this.snack.open(
              `Справочники: ${okDicts}, атрибуты: ${okAttrs}`,
              'OK',
              { duration: 3500 },
            );
            this.clearLlmDraft();
            this.llmText = '';
          } else {
            const codes = failed.map((f) => f.code).join(', ');
            this.snack.open(
              `Частично: справочники ${okDicts}, атрибуты ${okAttrs}; ошибки: ${codes}`,
              'OK',
              { duration: 6000 },
            );
          }
          this.loadTree();
        },
        error: () => {
          this.applyingLlm = false;
          this.snack.open('Ошибка применения черновика', 'OK', { duration: 4000 });
          this.loadTree();
        },
      });
  }

  /** Create pt_refdicts + pt_refdata; treat "already exists" as success. */
  private applyOneRefdict(dict: LlmSchemaRefDictDraft) {
    const code = (dict.code || '').trim();
    const name = (dict.name || '').trim() || code;
    const items = dict.items ?? [];
    return this.refDictsService.createDict({ code, name }).pipe(
      map(() => true),
      catchError((err) => {
        const msg = String(err?.error?.message ?? err?.message ?? '');
        if (/already exists/i.test(msg) || err?.status === 400) {
          return of(true);
        }
        return of(false);
      }),
      concatMap((dictOk) => {
        if (!dictOk) {
          return of({
            ok: false as const,
            kind: 'refdict' as const,
            code,
            message: 'Не удалось создать справочник',
          });
        }
        if (!items.length) {
          return of({ ok: true as const, kind: 'refdict' as const, code });
        }
        return from(items).pipe(
          concatMap((item) =>
            this.refDictsService
              .createItem(code, {
                code: (item.code || '').trim(),
                name: (item.name || '').trim() || (item.code || '').trim(),
              })
              .pipe(
                map(() => true),
                catchError((err) => {
                  const msg = String(err?.error?.message ?? err?.message ?? '');
                  if (/already exists/i.test(msg) || err?.status === 400) {
                    return of(true);
                  }
                  return of(false);
                }),
              ),
          ),
          toArray(),
          map((itemResults) => {
            const failedItems = itemResults.filter((ok) => !ok).length;
            if (failedItems > 0) {
              return {
                ok: false as const,
                kind: 'refdict' as const,
                code,
                message: `Ошибки значений: ${failedItems}`,
              };
            }
            return { ok: true as const, kind: 'refdict' as const, code };
          }),
        );
      }),
    );
  }

  private onLlmAssistResponse(response: LlmAssistResponse): void {
    this.askingLlm = false;
    if (!response.success) {
      const msg =
        response.errors?.filter(Boolean).join('; ') || 'LLM не вернул черновик атрибутов';
      this.snack.open(msg, 'OK', { duration: 5000 });
      return;
    }
    const draft = response.result as LlmSchemaDraft | undefined;
    const attrs = draft?.attributes ?? [];
    const refdicts = draft?.refdicts ?? [];
    if (!attrs.length && !refdicts.length) {
      this.snack.open('Пустой черновик', 'OK', { duration: 3500 });
      return;
    }
    this.llmDraft = attrs;
    this.llmRefdicts = refdicts;
    this.llmWarnings = response.warnings ?? [];
    if (this.llmWarnings.length) {
      this.snack.open(this.llmWarnings.join('; '), 'OK', { duration: 5000 });
    }
  }

  /** Сначала более короткий varPath, затем OBJECT. */
  private orderSchemaDraft(attrs: LlmSchemaAttributeDraft[]): LlmSchemaAttributeDraft[] {
    return [...attrs].sort((a, b) => {
      const depth = this.pathDepth(a.varPath) - this.pathDepth(b.varPath);
      if (depth !== 0) {
        return depth;
      }
      const ao = (a.varType || '').toUpperCase() === 'OBJECT' ? 0 : 1;
      const bo = (b.varType || '').toUpperCase() === 'OBJECT' ? 0 : 1;
      return ao - bo;
    });
  }

  private pathDepth(path: string | null | undefined): number {
    const p = (path || '').trim();
    if (!p) {
      return 0;
    }
    return p.split('.').length + (p.match(/\[/g)?.length ?? 0);
  }

  private resolveDraftParentId(
    attr: LlmSchemaAttributeDraft,
    knownNodes: { id: number; varPath: string }[],
  ): number | null {
    if (attr.parent_id != null) {
      return attr.parent_id;
    }
    const childPath = (attr.varPath || '').trim();
    if (!childPath) {
      return null;
    }
    let bestPath = '';
    let bestId: number | null = null;
    for (const node of knownNodes) {
      const parentPath = (node.varPath || '').trim();
      if (!parentPath || parentPath === childPath) {
        continue;
      }
      if (childPath.startsWith(parentPath + '.') || childPath.startsWith(parentPath + '[')) {
        if (parentPath.length > bestPath.length) {
          bestPath = parentPath;
          bestId = node.id;
        }
      }
    }
    return bestId;
  }

  private draftToLobVar(
    attr: LlmSchemaAttributeDraft,
    knownNodes: { id: number; varPath: string }[],
  ): LobVar {
    const varType = (attr.varType || 'IN').trim() || 'IN';
    const varDataType =
      (attr.varDataType || '').trim() ||
      (varType.toUpperCase() === 'OBJECT' ? 'OBJECT' : 'STRING');
    return {
      varCode: (attr.varCode || '').trim(),
      varName: (attr.varName || '').trim(),
      varPath: (attr.varPath || '').trim() || (attr.varCode || '').trim(),
      varType,
      varDataType,
      varValue: attr.varValue ?? '',
      varNr: '0',
      id: 0,
      parent_id: this.resolveDraftParentId(attr, knownNodes),
      varList: attr.varList ?? null,
      format: attr.format ?? null,
      example: attr.example ?? null,
      isSystem: false,
      isDeleted: false,
      defaultState: 'ENABLED',
    };
  }

  loadTree(): void {
    if (!this.selectedModelCode) {
      this.treeTableData = [];
      return;
    }
    this.loadingTree = true;
    this.varsService.loadAttributes(this.selectedModelCode).subscribe({
      next: (rows) => {
        this.treeTableData = this.excludeTextVarTypeRows(rows ?? []);
        this.loadingTree = false;
      },
      error: (err) => {
        this.loadingTree = false;
        this.treeTableData = [];
        this.snack.open(err?.error?.message ?? 'Не удалось загрузить схему', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  /**
   * Не показывать узлы с {@code varType = TEXT} (шаблоны digests/ПФ).
   * Вложенный OBJECT без оставшихся потомков убирается;
   * корневой OBJECT (пустой {@code parent_id}) всегда остаётся (ADDRESS/DOCUMENT/PARTY).
   */
  private excludeTextVarTypeRows(rows: TreeTableSourceRow[]): TreeTableSourceRow[] {
    const withoutText = rows.filter(
      (r) => (r.varType?.trim().toUpperCase() ?? '') !== 'TEXT',
    );
    const byId = new Map(withoutText.map((r) => [r.id, r]));
    const childrenByParent = new Map<number, TreeTableSourceRow[]>();
    for (const r of withoutText) {
      if (r.parent_id == null) continue;
      let list = childrenByParent.get(r.parent_id);
      if (!list) {
        list = [];
        childrenByParent.set(r.parent_id, list);
      }
      list.push(r);
    }

    const keep = new Set<number>();
    const visit = (id: number): boolean => {
      const row = byId.get(id);
      if (!row) return false;
      const kids = childrenByParent.get(id) ?? [];
      if (!isObjectVarTypeRow(row)) {
        keep.add(id);
        for (const c of kids) visit(c.id);
        return true;
      }
      let any = false;
      for (const c of kids) {
        if (visit(c.id)) any = true;
      }
      const isRoot = row.parent_id == null || !byId.has(row.parent_id);
      if (any || isRoot) {
        keep.add(id);
        return true;
      }
      return false;
    };

    for (const r of withoutText) {
      if (r.parent_id == null || !byId.has(r.parent_id)) {
        visit(r.id);
      }
    }
    return withoutText.filter((r) => keep.has(r.id));
  }

  onShowDeletedSchemaChange(): void {
    // TreeTable reacts to [showDeleted] binding.
  }

  /** Полный JSON документа по схеме ({@code GET …/attributes/metadata}). */
  generateExampleJson(): void {
    if (!this.selectedModelCode || this.generatingExample) {
      return;
    }
    const code = this.selectedModelCode;
    this.generatingExample = true;
    this.varsService.getAttributesMetadataJson(code).subscribe({
      next: (object) => {
        this.generatingExample = false;
        this.dialog.open(ContractSchemaJsonDialog, {
          width: '800px',
          maxHeight: '80vh',
          data: {
            title: `Пример JSON — ${code}`,
            object,
          },
        });
      },
      error: (err) => {
        this.generatingExample = false;
        this.snack.open(err?.error?.message ?? 'Не удалось сгенерировать пример JSON', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  onTreeTableEdit(node: TreeTableSourceRow): void {
    this.schemaTreeTable?.openEditRowDialog(node);
  }

  onTreeTableCreate(parent: TreeTableSourceRow): void {
    if (!isObjectVarTypeRow(parent)) {
      this.snack.open('Дочерние элементы можно добавлять только к OBJECT', 'OK', {
        duration: 3000,
      });
      return;
    }
    this.schemaTreeTable?.openCreateChildDialog(parent);
  }

  /** Переключение ENABLED ↔ DISABLED без открытия диалога. */
  onToggleDefaultState(node: TreeTableSourceRow): void {
    if (!this.selectedModelCode) {
      return;
    }
    const next: 'ENABLED' | 'DISABLED' =
      node.defaultState === 'DISABLED' ? 'ENABLED' : 'DISABLED';
    const body = this.toLobVar({ ...node, defaultState: next });
    this.varsService.updateAttribute(this.selectedModelCode, body).subscribe({
      next: (saved) => {
        this.applyLobVarToRow(node, saved);
        node.defaultState = next;
        this.treeTableData = [...this.treeTableData];
        this.snack.open(
          next === 'DISABLED'
            ? `Отключено: ${node.varName}`
            : `Включено: ${node.varName}`,
          'OK',
          { duration: 2500 },
        );
      },
      error: (err) => {
        this.snack.open(err?.error?.message ?? 'Не удалось изменить статус', 'OK', {
          duration: 4000,
        });
        this.loadTree();
      },
    });
  }

  onSchemaTreeRowUpdated(row: TreeTableSourceRow): void {
    if (!this.selectedModelCode) return;
    const body = this.toLobVar(row);
    this.varsService.updateAttribute(this.selectedModelCode, body).subscribe({
      next: () => {
        this.snack.open('Атрибут сохранён', 'OK', { duration: 2500 });
        this.loadTree();
      },
      error: (err) => {
        this.snack.open(err?.error?.message ?? 'Ошибка сохранения атрибута', 'OK', {
          duration: 4000,
        });
        this.loadTree();
      },
    });
  }

  onSchemaTreeChildCreate(payload: TreeTableChildCreatePayload<TreeTableSourceRow>): void {
    if (!this.selectedModelCode) return;
    const d = payload.draft;
    const parent = this.treeTableData.find((r) => r.id === payload.parentId);
    const body: LobVar = {
      varCode: d.varCode.trim(),
      varName: d.varName.trim(),
      varPath: (d.varPath ?? '').trim() || d.varCode.trim(),
      varType: d.varType ?? 'IN',
      varDataType: d.varDataType ?? 'STRING',
      varValue: d.varValue ?? '',
      varNr: String(d.varNr ?? 0),
      id: 0,
      parent_id: parent?.id ?? null,
      varList: d.varList ?? null,
      format: d.format ?? null,
      example: d.example ?? null,
      isSystem: false,
      isDeleted: false,
      defaultState: d.defaultState === 'DISABLED' ? 'DISABLED' : 'ENABLED',
    };
    this.varsService.createAttribute(this.selectedModelCode, body).subscribe({
      next: () => {
        this.snack.open('Атрибут добавлен', 'OK', { duration: 2500 });
        this.loadTree();
      },
      error: (err) => {
        this.snack.open(err?.error?.message ?? 'Ошибка создания атрибута', 'OK', {
          duration: 4000,
        });
      },
    });
  }

  onTreeTableDelete(node: TreeTableSourceRow): void {
    if (!this.selectedModelCode) return;
    if (node.isSystem) {
      this.snack.open('Системный атрибут нельзя удалить', 'OK', { duration: 3000 });
      this.loadTree();
      return;
    }
    const hasChildren = this.treeTableData.some(
      (r) => r.parent_id === node.id && !r.isDeleted,
    );
    if (hasChildren) {
      this.snack.open('Сначала удалите дочерние атрибуты', 'OK', { duration: 3500 });
      this.loadTree();
      return;
    }
    const body = this.toLobVar(node);
    this.varsService.deleteAttribute(this.selectedModelCode, body).subscribe({
      next: () => {
        this.snack.open(`Удалено: ${node.varName} (${node.varCode})`, 'OK', { duration: 3500 });
        this.loadTree();
      },
      error: (err) => {
        this.snack.open(err?.error?.message ?? 'Ошибка удаления', 'OK', { duration: 4000 });
        this.loadTree();
      },
    });
  }

  private toLobVar(row: TreeTableSourceRow): LobVar {
    return {
      varCode: row.varCode,
      varName: row.varName,
      varPath: row.varPath ?? '',
      varType: row.varType ?? 'IN',
      varDataType: row.varDataType ?? 'STRING',
      varValue: row.varValue ?? '',
      varNr: String(row.varNr ?? 0),
      id: row.id ?? 0,
      parent_id: row.parent_id ?? null,
      varList: row.varList ?? null,
      format: row.format ?? null,
      example: row.example ?? null,
      isSystem: !!row.isSystem,
      isDeleted: !!row.isDeleted,
      defaultState: row.defaultState === 'DISABLED' ? 'DISABLED' : 'ENABLED',
    };
  }

  private applyLobVarToRow(target: TreeTableSourceRow, lob: LobVar): void {
    target.parent_id = lob.parent_id ?? target.parent_id ?? null;
    target.varCode = lob.varCode;
    target.varName = lob.varName;
    target.name = lob.varName ?? '';
    target.varType = lob.varType;
    target.varPath = lob.varPath ?? '';
    target.varDataType =
      typeof lob.varDataType === 'string' ? lob.varDataType : target.varDataType ?? 'STRING';
    target.varValue = lob.varValue ?? '';
    const nr = Number(String(lob.varNr ?? '').trim());
    target.varNr = Number.isFinite(nr) ? nr : target.varNr ?? 0;
    target.varList = lob.varList ?? undefined;
    target.format = lob.format ?? undefined;
    target.example = lob.example ?? undefined;
    target.isSystem = lob.isSystem;
    target.defaultState =
      (lob.defaultState || '').toUpperCase() === 'DISABLED' ? 'DISABLED' : 'ENABLED';
  }
}

@Component({
  selector: 'app-contract-schema-json-dialog',
  standalone: true,
  imports: [MatDialogModule, MatButtonModule, MatIconModule, JsonPipe],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <div mat-dialog-content class="json-dialog-content">
      <pre>{{ data.object | json }}</pre>
    </div>
    <div mat-dialog-actions align="end">
      <button mat-button type="button" (click)="copyToClipboard()">
        <mat-icon>content_copy</mat-icon>
        Копировать
      </button>
      <button mat-flat-button color="primary" mat-dialog-close type="button">Закрыть</button>
    </div>
  `,
  styles: [
    `
      .json-dialog-content {
        max-height: 60vh;
        overflow: auto;
      }
      pre {
        margin: 0;
        padding: 16px;
        background: #f5f5f5;
        border-radius: 4px;
        font-family: 'Courier New', Courier, monospace;
        font-size: 13px;
        line-height: 1.5;
        white-space: pre-wrap;
        word-wrap: break-word;
      }
    `,
  ],
})
export class ContractSchemaJsonDialog {
  constructor(@Inject(MAT_DIALOG_DATA) public data: { title: string; object: unknown }) {}

  copyToClipboard(): void {
    const jsonString = JSON.stringify(this.data.object, null, 2);
    void navigator.clipboard.writeText(jsonString);
  }
}
