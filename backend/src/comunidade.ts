// Melhorias que vêm de todos os usuários, sem identificar ninguém:
// - correções de peso das fotos (alimento, peso que a foto disse, peso que a pessoa salvou);
// - produtos lidos pela foto do rótulo, guardados pelo código de barras para o próximo que escanear.
// Fica no D1 da Cloudflare (plano gratuito: 100 mil gravações e 5 milhões de leituras por dia).

import type { Produto } from "./produtos";

export interface Correcao {
  taco_id: number;
  bruto: number;
  final: number;
}

export interface Comunidade {
  /** Grava as correções de um usuário; false se ele já enviou hoje (evita que uma pessoa sozinha puxe a média). */
  registrarCorrecoes(usuario: string, dia: string, itens: Correcao[]): Promise<boolean>;
  /** Fator de correção por alimento, só dos que já têm correções suficientes. */
  fatores(ids: number[]): Promise<Map<number, number>>;
  produto(codigo: string): Promise<Produto | null>;
  /** Guarda (ou atualiza) um produto escaneado por alguém; cada escaneada conta como uso. */
  salvarProduto(p: Produto): Promise<void>;
  /** Produtos já escaneados por qualquer usuário, os mais usados primeiro. */
  buscar(q: string): Promise<Produto[]>;
}

/** Correções mínimas antes de mexer na estimativa de todo mundo. */
export const MINIMO_CORRECOES = 20;
export const MAX_POR_ENVIO = 30;

/** Fica só com correções que fazem sentido; a razão é limitada para um erro de digitação não puxar a média. */
export function limparCorrecoes(bruto: unknown): Correcao[] {
  if (!Array.isArray(bruto)) return [];
  const vistos = new Set<number>();
  const ok: Correcao[] = [];
  for (const x of bruto) {
    if (typeof x !== "object" || x === null) continue;
    const { taco_id, bruto: b, final: f } = x as Record<string, unknown>;
    if (typeof taco_id !== "number" || !Number.isInteger(taco_id) || taco_id <= 0 || taco_id >= 100000) continue;
    if (typeof b !== "number" || typeof f !== "number" || !(b >= 5 && b <= 2000) || !(f > 0 && f <= 3000)) continue;
    if (vistos.has(taco_id)) continue;
    vistos.add(taco_id);
    ok.push({ taco_id, bruto: b, final: f });
    if (ok.length >= MAX_POR_ENVIO) break;
  }
  return ok;
}

/** Texto sem acento e minúsculo, para buscar por nome e marca. */
export function normalizar(s: string): string {
  return s
    .normalize("NFD")
    .replace(/\p{M}+/gu, "")
    .toLowerCase()
    .replace(/[^a-z0-9 ]/g, " ")
    .replace(/ +/g, " ")
    .trim();
}

/** Palavras da busca (até 5), cada uma vira um LIKE; ignora palavras curtas como "de". */
export function palavrasDaBusca(q: string): string[] {
  return normalizar(q).split(" ").filter((p) => p.length >= 2 && !["de", "da", "do", "com", "sem"].includes(p)).slice(0, 5);
}

/** log da razão final/bruto, limitada entre 1/3 e 3. */
export function logRazao(c: Correcao): number {
  return Math.log(Math.min(Math.max(c.final / c.bruto, 1 / 3), 3));
}

/** Média geométrica das correções, limitada a ±40%. Null se ainda tem poucas. */
export function fatorDe(n: number, somaLog: number): number | null {
  if (n < MINIMO_CORRECOES) return null;
  return Math.min(Math.max(Math.exp(somaLog / n), 0.6), 1.4);
}

/** Aplica o fator coletivo nos pesos que a foto estimou. */
export function aplicarFatores<T extends { taco_id: number | null; gramas: number }>(itens: T[], fatores: Map<number, number>): T[] {
  return itens.map((i) => {
    const f = i.taco_id != null ? fatores.get(i.taco_id) : undefined;
    return f ? { ...i, gramas: Math.round(i.gramas * f) } : i;
  });
}

const ESQUEMA = [
  "CREATE TABLE IF NOT EXISTS correcoes (taco_id INTEGER PRIMARY KEY, n INTEGER NOT NULL, soma_log REAL NOT NULL)",
  "CREATE TABLE IF NOT EXISTS envios (usuario TEXT NOT NULL, dia TEXT NOT NULL, PRIMARY KEY (usuario, dia))",
  "CREATE TABLE IF NOT EXISTS produtos (codigo TEXT PRIMARY KEY, dados TEXT NOT NULL, busca TEXT NOT NULL, usos INTEGER NOT NULL, atualizado INTEGER NOT NULL)",
];
let esquemaPronto = false;

export function comunidadeD1(db: D1Database): Comunidade {
  const preparar = async () => {
    if (esquemaPronto) return;
    await db.batch(ESQUEMA.map((s) => db.prepare(s)));
    esquemaPronto = true;
  };
  return {
    async registrarCorrecoes(usuario, dia, itens) {
      await preparar();
      const r = await db.prepare("INSERT OR IGNORE INTO envios (usuario, dia) VALUES (?, ?)").bind(usuario, dia).run();
      if (!r.meta.changes) return false;
      if (itens.length === 0) return true;
      await db.batch(
        itens.map((c) =>
          db
            .prepare(
              "INSERT INTO correcoes (taco_id, n, soma_log) VALUES (?, 1, ?) ON CONFLICT(taco_id) DO UPDATE SET n = n + 1, soma_log = soma_log + excluded.soma_log",
            )
            .bind(c.taco_id, logRazao(c)),
        ),
      );
      return true;
    },
    async fatores(ids) {
      const m = new Map<number, number>();
      const unicos = [...new Set(ids)].filter((i) => Number.isInteger(i)).slice(0, 50);
      if (unicos.length === 0) return m;
      await preparar();
      const { results } = await db
        .prepare(`SELECT taco_id, n, soma_log FROM correcoes WHERE taco_id IN (${unicos.map(() => "?").join(",")})`)
        .bind(...unicos)
        .all<{ taco_id: number; n: number; soma_log: number }>();
      for (const r of results) {
        const f = fatorDe(r.n, r.soma_log);
        if (f != null) m.set(r.taco_id, f);
      }
      return m;
    },
    async produto(codigo) {
      await preparar();
      const r = await db.prepare("SELECT dados FROM produtos WHERE codigo = ?").bind(codigo).first<{ dados: string }>();
      return r ? (JSON.parse(r.dados) as Produto) : null;
    },
    async salvarProduto(p) {
      if (!p.codigo) return;
      await preparar();
      await db
        .prepare(
          "INSERT INTO produtos (codigo, dados, busca, usos, atualizado) VALUES (?, ?, ?, 1, ?) " +
            "ON CONFLICT(codigo) DO UPDATE SET dados = excluded.dados, busca = excluded.busca, usos = usos + 1, atualizado = excluded.atualizado",
        )
        .bind(p.codigo, JSON.stringify(p), normalizar(`${p.nome} ${p.marca}`), Date.now())
        .run();
    },
    async buscar(q) {
      const palavras = palavrasDaBusca(q);
      if (palavras.length === 0) return [];
      await preparar();
      const { results } = await db
        .prepare(`SELECT dados FROM produtos WHERE ${palavras.map(() => "busca LIKE ?").join(" AND ")} ORDER BY usos DESC LIMIT 15`)
        .bind(...palavras.map((p) => `%${p}%`))
        .all<{ dados: string }>();
      return results.map((r) => JSON.parse(r.dados) as Produto);
    },
  };
}
