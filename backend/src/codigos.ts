// Códigos de acesso gratuito (testadores, família, amigos). Ficam no D1, valem para 1 aparelho
// e podem ser cancelados. O app envia "codigo:CODIGO:APARELHO" no lugar do comprovante do Google Play.

import type { Assinatura } from "./play";

export const PREFIXO_CODIGO = "codigo:";

const TABELA =
  "CREATE TABLE IF NOT EXISTS codigos (codigo TEXT PRIMARY KEY, dias INTEGER NOT NULL, aparelho TEXT, expira INTEGER, cancelado INTEGER NOT NULL DEFAULT 0, criado INTEGER NOT NULL, nota TEXT)";
let pronto = false;

/** Maiúsculas, sem espaços; aceita com ou sem hífen. */
export function normalizarCodigo(c: unknown): string | null {
  if (typeof c !== "string") return null;
  const limpo = c.toUpperCase().replace(/[^A-Z0-9]/g, "");
  return limpo.length >= 6 && limpo.length <= 24 ? limpo : null;
}

export function aparelhoValido(a: unknown): string | null {
  return typeof a === "string" && /^[A-Za-z0-9-]{16,64}$/.test(a) ? a : null;
}

/** Separa "codigo:CODIGO:APARELHO" do comprovante. */
export function lerFichaDeCodigo(token: string): { codigo: string; aparelho: string } | null {
  if (!token.startsWith(PREFIXO_CODIGO)) return null;
  const [, c, a] = token.split(":");
  const codigo = normalizarCodigo(c);
  const aparelho = aparelhoValido(a);
  return codigo && aparelho ? { codigo, aparelho } : null;
}

const SEM_ACESSO: Assinatura = { estado: "sem_assinatura", temAcesso: false, expiraEm: null, plano: null };

interface Linha {
  dias: number;
  aparelho: string | null;
  expira: number | null;
  cancelado: number;
}

async function preparar(db: D1Database) {
  if (pronto) return;
  await db.prepare(TABELA).run();
  pronto = true;
}

function resultado(l: Linha, agora: number): Assinatura {
  if (l.cancelado) return { ...SEM_ACESSO, estado: "expirada" };
  if (l.expira != null && l.expira <= agora) return { ...SEM_ACESSO, estado: "expirada", plano: "codigo" };
  return { estado: "ativa", temAcesso: true, expiraEm: l.expira != null ? new Date(l.expira).toISOString() : null, plano: "codigo" };
}

/** Confere um código já resgatado, para o aparelho que o resgatou. Sem resgate prévio, não dá acesso. */
export async function verificarCodigo(db: D1Database, codigo: string, aparelho: string, agora = Date.now()): Promise<Assinatura> {
  await preparar(db);
  const l = await db.prepare("SELECT dias, aparelho, expira, cancelado FROM codigos WHERE codigo = ?").bind(codigo).first<Linha>();
  if (!l || l.aparelho !== aparelho) return SEM_ACESSO;
  return resultado(l, agora);
}

export type ResultadoResgate =
  | { ok: true; assinatura: Assinatura }
  | { ok: false; motivo: "invalido" | "em_uso" | "cancelado" | "expirado" };

/** Primeiro uso: prende o código ao aparelho e começa a contar a validade. Repetir no mesmo aparelho é permitido. */
export async function resgatarCodigo(db: D1Database, codigo: string, aparelho: string, agora = Date.now()): Promise<ResultadoResgate> {
  await preparar(db);
  const l = await db.prepare("SELECT dias, aparelho, expira, cancelado FROM codigos WHERE codigo = ?").bind(codigo).first<Linha>();
  if (!l) return { ok: false, motivo: "invalido" };
  if (l.cancelado) return { ok: false, motivo: "cancelado" };
  if (l.aparelho && l.aparelho !== aparelho) return { ok: false, motivo: "em_uso" };
  if (!l.aparelho) {
    const expira = l.dias > 0 ? agora + l.dias * 24 * 3600 * 1000 : null;
    await db.prepare("UPDATE codigos SET aparelho = ?, expira = ? WHERE codigo = ? AND aparelho IS NULL").bind(aparelho, expira, codigo).run();
    // Outro aparelho pode ter chegado primeiro no mesmo instante: confere de novo.
    const de_novo = await db.prepare("SELECT dias, aparelho, expira, cancelado FROM codigos WHERE codigo = ?").bind(codigo).first<Linha>();
    if (!de_novo || de_novo.aparelho !== aparelho) return { ok: false, motivo: "em_uso" };
    return { ok: true, assinatura: resultado(de_novo, agora) };
  }
  const a = resultado(l, agora);
  return a.temAcesso ? { ok: true, assinatura: a } : { ok: false, motivo: "expirado" };
}
