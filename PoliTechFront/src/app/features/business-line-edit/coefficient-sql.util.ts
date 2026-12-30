import type { BusinessLineCoefficientColumn } from '../../shared/services/business-line-edit.service';

function normalizeOperator(op: string | undefined | null, varDataType?: string | null): string | null {
  if (op == null) {
    return null;
  }
  const s = op.trim().toUpperCase();
  if ((varDataType ?? '').trim().toUpperCase() === 'ARRAY_STRING') {
    return s === 'IN' ? 'IN' : null;
  }
  switch (s) {
    case '=':
    case '>':
    case '<':
    case '>=':
    case '<=':
    case '<>':
      return s;
    case 'LIKE':
      return 'LIKE';
    default:
      return null;
  }
}

function normalizeResultAggregate(raw: string | undefined | null): string | null {
  if (raw == null || raw.trim() === '') {
    return null;
  }
  const value = raw.trim().toUpperCase();
  if (value === 'SUM' || value === 'MAX' || value === 'MIN' || value === 'AVG') {
    return value.toLowerCase();
  }
  return null;
}

function normalizeOrder(order: string | undefined | null): string | null {
  if (order == null) {
    return null;
  }
  const s = order.trim().toUpperCase();
  switch (s) {
    case 'ASC':
    case 'DESC':
      return s;
    default:
      return null;
  }
}

interface ColumnCondition {
  predicate: string;
  orderExpression: string;
  sortOrder: string | null;
}

/** Как CoefficientServiceImpl#getSQL (coefficient_data); calculatorId=0 — плейсхолдер для ЛБ. */
export function buildCoefficientDataSqlTemplate(
  calculatorId: number | string,
  coefficientCode: string,
  columns: BusinessLineCoefficientColumn[],
  resultAggregate?: string | null,
): string | null {
  if (coefficientCode == null || columns == null) {
    return null;
  }
  const arrayColumn = columns.some((col) => (col?.varDataType ?? '').trim().toUpperCase() === 'ARRAY_STRING');
  const arrayAggregate = arrayColumn ? normalizeResultAggregate(resultAggregate) : null;
  if (arrayColumn && arrayAggregate == null) {
    return null;
  }

  let sql = arrayColumn
    ? `select ${arrayAggregate}(result_value) from coefficient_data where calculator_id = `
    : 'select result_value from coefficient_data where calculator_id = ';
  sql += String(calculatorId);
  sql += " and coefficient_code = '";
  sql += String(coefficientCode).replace(/'/g, "''");
  sql += "'";

  const byColumn = new Map<number, ColumnCondition>();

  for (const col of columns) {
    if (col == null) {
      continue;
    }
    const varCode = col.varCode;
    const nr1 = parseInt(String(col.nr).trim(), 10);
    if (Number.isNaN(nr1)) {
      return null;
    }
    if (byColumn.has(nr1)) {
      return null;
    }
    const nr = String(nr1 - 1);
    const op = col.conditionOperator;
    const varDataType = col.varDataType;

    if (varCode == null || op == null) {
      return null;
    }
    if (!/^(10|[0-9])$/.test(nr)) {
      return null;
    }

    const operator = normalizeOperator(op, varDataType);
    if (operator == null) {
      return null;
    }

    const arrayType = (varDataType ?? '').trim().toUpperCase() === 'ARRAY_STRING';
    const number = varDataType != null && varDataType.toUpperCase() === 'NUMBER';
    const orderExpression = number
      ? `to_number(col${nr},'9999999999.99')`
      : `col${nr}`;
    const predicate = arrayType
      ? `col${nr} IN :${varCode}`
      : number
        ? `${orderExpression} ${operator}:${varCode}`
        : `col${nr} ${operator} :${varCode}`;

    byColumn.set(nr1, {
      predicate,
      orderExpression,
      sortOrder: normalizeOrder(col.sortOrder),
    });
  }

  let orderBy = '';
  for (const condition of byColumn.values()) {
    sql += ` AND ${condition.predicate}`;
    if (!arrayColumn && condition.sortOrder) {
      orderBy += orderBy.length === 0 ? ' order by ' : ', ';
      orderBy += `${condition.orderExpression} ${condition.sortOrder}`;
    }
  }

  if (arrayColumn) {
    return sql;
  }
  if (orderBy.length > 0) {
    sql += orderBy;
  }
  sql += ' limit 1';
  return sql;
}
