#!/usr/bin/env node
// Gerencia os códigos de acesso gratuito (testadores, família). Rode dentro da pasta backend.
//   node scripts/codigos.mjs criar 5 30 "testadores"   -> 5 códigos de 30 dias (depois do 1º uso). 0 dias = vitalício
//   node scripts/codigos.mjs listar
//   node scripts/codigos.mjs cancelar TESTE-ABCD-EFGH
import { execFileSync } from "node:child_process";
import { randomInt } from "node:crypto";
import { fileURLToPath } from "node:url";

const ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"; // sem O/0/I/1/L, para ninguém errar ao digitar
const BANCO = "pratocerto";

// Chama o wrangler direto pelo Node (sem npx), para funcionar igual no Windows, Mac e Linux.
const WRANGLER = fileURLToPath(new URL("../node_modules/wrangler/bin/wrangler.js", import.meta.url));

function d1(sql) {
  const saida = execFileSync(process.execPath, [WRANGLER, "d1", "execute", BANCO, "--remote", "--json", "--command", sql], { encoding: "utf8" });
  return JSON.parse(saida)[0]?.results ?? [];
}

const TABELA =
  "CREATE TABLE IF NOT EXISTS codigos (codigo TEXT PRIMARY KEY, dias INTEGER NOT NULL, aparelho TEXT, expira INTEGER, cancelado INTEGER NOT NULL DEFAULT 0, criado INTEGER NOT NULL, nota TEXT)";

function novoCodigo() {
  let s = "";
  for (let i = 0; i < 8; i++) s += ALFABETO[randomInt(ALFABETO.length)];
  return s; // 31^8 ≈ 850 bilhões de combinações
}
const bonito = (c) => `TESTE-${c.slice(0, 4)}-${c.slice(4)}`;
const limpar = (c) => c.toUpperCase().replace(/[^A-Z0-9]/g, "");
const texto = (t) => `'${String(t ?? "").replace(/'/g, "''").slice(0, 80)}'`;

const [, , cmd, ...args] = process.argv;
d1(TABELA);

if (cmd === "criar") {
  const qtd = Number(args[0] ?? 1);
  const dias = Number(args[1] ?? 30);
  const nota = args[2] ?? "";
  if (!(qtd >= 1 && qtd <= 50) || !(dias >= 0 && dias <= 3650)) {
    console.error("Uso: criar <quantidade 1-50> <dias; 0 = vitalício> [nota]");
    process.exit(1);
  }
  const codigos = Array.from({ length: qtd }, novoCodigo);
  const valores = codigos.map((c) => `('TESTE${c}', ${dias}, NULL, NULL, 0, ${Date.now()}, ${texto(nota)})`).join(",");
  d1(`INSERT INTO codigos (codigo, dias, aparelho, expira, cancelado, criado, nota) VALUES ${valores}`);
  console.log(dias === 0 ? "Códigos vitalícios criados:" : `Códigos de ${dias} dias (contam a partir do 1º uso) criados:`);
  for (const c of codigos) console.log("  " + bonito(c));
} else if (cmd === "listar") {
  const linhas = d1("SELECT codigo, dias, aparelho IS NOT NULL AS usado, expira, cancelado, nota FROM codigos ORDER BY criado DESC");
  for (const l of linhas) {
    const estado = l.cancelado ? "cancelado" : l.usado ? (l.expira ? `usado, vale até ${new Date(l.expira).toLocaleDateString("pt-BR")}` : "usado, vitalício") : "ainda não usado";
    console.log(`${bonito(l.codigo.replace(/^TESTE/, ""))}  ${l.dias === 0 ? "vitalício" : l.dias + " dias"}  ${estado}  ${l.nota ?? ""}`);
  }
  if (linhas.length === 0) console.log("Nenhum código criado ainda.");
} else if (cmd === "cancelar" && args[0]) {
  d1(`UPDATE codigos SET cancelado = 1 WHERE codigo = ${texto(limpar(args[0]))}`);
  console.log("Cancelado (vale em até 10 minutos).");
} else {
  console.error('Comandos: criar <qtd> <dias> [nota] | listar | cancelar <codigo>');
  process.exit(1);
}
