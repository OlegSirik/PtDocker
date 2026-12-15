import fs from "fs";
import path from "path";

const ROOT = path.resolve("src/main/resources/bootstrap");

function walk(dir, out = []) {
  for (const name of fs.readdirSync(dir)) {
    const full = path.join(dir, name);
    const st = fs.statSync(full);
    if (st.isDirectory()) walk(full, out);
    else if (name.endsWith(".json")) out.push(full);
  }
  return out;
}

function migrateFiles(files) {
  if (!Array.isArray(files)) return 0;
  let n = 0;
  for (const f of files) {
    if (!f || typeof f !== "object") continue;
    const wasStatic = f.isStatic === true || f.staticFile === true;
    delete f.isStatic;
    delete f.staticFile;
    if (!f.fileRenderType) {
      f.fileRenderType = wasStatic ? "STATIC" : "FORM";
    }
    n++;
  }
  return n;
}

function visit(node, stats) {
  if (!node || typeof node !== "object") return;
  if (Array.isArray(node)) {
    for (const item of node) visit(item, stats);
    return;
  }
  if (Array.isArray(node.files)) {
    stats.count += migrateFiles(node.files);
  }
  for (const v of Object.values(node)) visit(v, stats);
}

let touched = 0;
for (const file of walk(ROOT)) {
  const data = JSON.parse(fs.readFileSync(file, "utf8"));
  const stats = { count: 0 };
  visit(data, stats);
  if (stats.count > 0) {
    fs.writeFileSync(file, JSON.stringify(data, null, 2) + "\n", "utf8");
    touched++;
    console.log(`${path.relative(ROOT, file)}: files=${stats.count}`);
  }
}
console.log(`Done. Updated ${touched} files.`);
