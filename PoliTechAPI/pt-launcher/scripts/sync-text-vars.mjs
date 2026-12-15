import fs from "fs";
import path from "path";

const ROOT = path.resolve("src/main/resources/bootstrap");
const SCHEMA = path.join(ROOT, "Metadata", "Insurance_contract.json");

const VAR_CODES = [
  "txt_ph_id",
  "txt_ph_id_serial",
  "txt_ph_id_number",
  "txt_ph_id_date",
  "txt_ph_id_whom",
  "txt_insurer",
  "txt_header",
  "txt_sumInsured",
  "txt_ph_citizenship",
  "txt_premium",
  "txt_paymentDate",
  "txt_period_text",
  "txt_issueDate",
  "txt_start_period",
  "txt_end_period",
  "io_digest",
  "ph_digest",
  "txt_pl_territory",
  "txt_pl_payment_frequency",
  "txt_ph",
  "txt",
];

function walk(dir, out = []) {
  for (const name of fs.readdirSync(dir)) {
    const full = path.join(dir, name);
    const st = fs.statSync(full);
    if (st.isDirectory()) {
      if (name === "Metadata") continue;
      walk(full, out);
    } else if (name.endsWith(".json")) {
      out.push(full);
    }
  }
  return out;
}

function isLobFile(filePath, data) {
  const base = path.basename(filePath).toLowerCase();
  if (base.includes("business-line") || base === "lob.json") return true;
  return Array.isArray(data.mpVars) && data.mpCode != null;
}

function isProductFile(filePath, data) {
  if (data.product && Array.isArray(data.product.vars)) return true;
  if (Array.isArray(data.vars) && data.code != null) return true;
  return false;
}

function toLobVar(src, existing) {
  return {
    varDataType: src.varDataType ?? "STRING",
    varCode: src.varCode,
    varName: src.varName ?? src.varCode,
    varPath: existing?.varPath ?? "",
    varType: "TEXT",
    varValue: src.varValue ?? "",
    varNr: src.varNr ?? existing?.varNr ?? null,
    id: existing?.id ?? null,
    parent_id: existing?.parent_id ?? null,
    varList: existing?.varList ?? null,
    isSystem: src.isSystem ?? false,
    isDeleted: existing?.isDeleted ?? false,
    defaultState: src.defaultState ?? "ENABLED",
    masterDocumentId: existing?.masterDocumentId ?? null,
    format: existing?.format ?? null,
    example: existing?.example ?? null,
  };
}

function toProductVar(src, existing) {
  return {
    varDataType: src.varDataType ?? "STRING",
    varCode: src.varCode,
    varName: src.varName ?? src.varCode,
    varPath: existing?.varPath ?? "",
    varType: "TEXT",
    varValue: src.varValue ?? "",
    varCdm: existing?.varCdm ?? null,
    varNr: src.varNr ?? existing?.varNr ?? null,
    id: existing?.id ?? null,
    parent_id: existing?.parent_id ?? null,
    varList: existing?.varList ?? "",
    format: existing?.format ?? null,
    example: existing?.example ?? null,
    isSystem: src.isSystem ?? false,
    isDeleted: existing?.isDeleted ?? false,
    isTarifFactor: existing?.isTarifFactor ?? false,
    isOptional: existing?.isOptional ?? true,
    name: existing?.name ?? null,
  };
}

function mergeVars(list, sourceByCode, kind) {
  if (!Array.isArray(list)) return { list: [], replaced: 0, added: 0 };
  const indexByCode = new Map();
  list.forEach((v, i) => {
    if (v && v.varCode) indexByCode.set(v.varCode, i);
  });
  let replaced = 0;
  let added = 0;
  for (const code of VAR_CODES) {
    const src = sourceByCode.get(code);
    if (!src) continue;
    const idx = indexByCode.get(code);
    const existing = idx != null ? list[idx] : null;
    const next = kind === "lob" ? toLobVar(src, existing) : toProductVar(src, existing);
    if (idx != null) {
      list[idx] = next;
      replaced++;
    } else {
      list.push(next);
      added++;
    }
  }
  return { list, replaced, added };
}

const schema = JSON.parse(fs.readFileSync(SCHEMA, "utf8"));
const attrs = schema.attributes || schema.attrs || schema.mpVars || [];
// Insurance_contract export uses "attributes" or just array at root?
let schemaVars = [];
if (Array.isArray(schema.attributes)) schemaVars = schema.attributes;
else if (Array.isArray(schema.vars)) schemaVars = schema.vars;
else if (Array.isArray(schema)) schemaVars = schema;
else {
  // find first array of objects with varCode
  for (const v of Object.values(schema)) {
    if (Array.isArray(v) && v.length && v[0] && v[0].varCode) {
      schemaVars = v;
      break;
    }
  }
}

const sourceByCode = new Map();
for (const v of schemaVars) {
  if (v && VAR_CODES.includes(v.varCode)) {
    sourceByCode.set(v.varCode, v);
  }
}

if (sourceByCode.size !== VAR_CODES.length) {
  const missing = VAR_CODES.filter((c) => !sourceByCode.has(c));
  console.error("Missing varCodes in schema:", missing.join(", "));
  process.exit(1);
}

const files = walk(ROOT);
let touched = 0;
for (const file of files) {
  const base = path.basename(file).toLowerCase();
  if (base.startsWith("calculator") || base.startsWith("calc_") || base.includes("test-")) {
    continue;
  }
  const raw = fs.readFileSync(file, "utf8");
  let data;
  try {
    data = JSON.parse(raw);
  } catch (e) {
    console.warn("Skip invalid JSON:", file);
    continue;
  }

  let replaced = 0;
  let added = 0;
  let changed = false;

  if (isLobFile(file, data) && Array.isArray(data.mpVars)) {
    const r = mergeVars(data.mpVars, sourceByCode, "lob");
    data.mpVars = r.list;
    replaced = r.replaced;
    added = r.added;
    changed = true;
  } else if (isProductFile(file, data)) {
    if (data.product && Array.isArray(data.product.vars)) {
      const r = mergeVars(data.product.vars, sourceByCode, "product");
      data.product.vars = r.list;
      replaced = r.replaced;
      added = r.added;
      changed = true;
    } else if (Array.isArray(data.vars)) {
      const r = mergeVars(data.vars, sourceByCode, "product");
      data.vars = r.list;
      replaced = r.replaced;
      added = r.added;
      changed = true;
    }
  }

  if (!changed) continue;

  fs.writeFileSync(file, JSON.stringify(data, null, 2) + "\n", "utf8");
  touched++;
  console.log(`${path.relative(ROOT, file)}: replaced=${replaced} added=${added}`);
}

console.log(`Done. Updated ${touched} files.`);
