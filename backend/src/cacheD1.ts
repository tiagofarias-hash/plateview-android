// Guarda chave/valor com validade no D1, no lugar do KV.
// Motivo: o KV gratuito só aceita 1.000 gravações por dia (≈ 400 fotos somando todos os usuários);
// o D1 gratuito aceita 100 mil. Mesmo formato (get/put com expirationTtl), então o resto do código não muda.

export interface CacheChaveValor {
  get(chave: string): Promise<string | null>;
  put(chave: string, valor: string, opts?: { expirationTtl?: number }): Promise<void>;
}

const CRIAR = "CREATE TABLE IF NOT EXISTS cache (chave TEXT PRIMARY KEY, valor TEXT NOT NULL, expira INTEGER)";
let pronto = false;

export function cacheD1(db: D1Database, agora: () => number = Date.now): CacheChaveValor {
  const preparar = async () => {
    if (pronto) return;
    await db.prepare(CRIAR).run();
    pronto = true;
  };
  return {
    async get(chave) {
      await preparar();
      const r = await db
        .prepare("SELECT valor FROM cache WHERE chave = ? AND (expira IS NULL OR expira > ?)")
        .bind(chave, agora())
        .first<{ valor: string }>();
      return r?.valor ?? null;
    },
    async put(chave, valor, opts) {
      await preparar();
      const expira = opts?.expirationTtl ? agora() + opts.expirationTtl * 1000 : null;
      await db.prepare("INSERT OR REPLACE INTO cache (chave, valor, expira) VALUES (?, ?, ?)").bind(chave, valor, expira).run();
      // De vez em quando apaga o que venceu, para o banco não crescer à toa.
      if (Math.random() < 0.005) await db.prepare("DELETE FROM cache WHERE expira IS NOT NULL AND expira <= ?").bind(agora()).run();
    },
  };
}
