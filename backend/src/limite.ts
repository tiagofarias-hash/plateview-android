/** Data de hoje no fuso de Brasília, no formato AAAA-MM-DD. */
export function hojeBrasil(agora: Date = new Date()): string {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "America/Sao_Paulo" }).format(agora);
}

export interface Contador {
  get(key: string): Promise<string | null>;
  put(key: string, value: string, opts?: { expirationTtl?: number }): Promise<void>;
}

/**
 * Conta uma foto para o usuário hoje. Devolve quantas ainda restam, ou null se o limite acabou.
 * Obs.: o KV não é atômico; em rajadas simultâneas o limite pode passar por 1 ou 2 fotos. Aceitável no MVP.
 */
export async function consumirFoto(kv: Contador, usuario: string, limite: number, agora = new Date()): Promise<number | null> {
  const chave = `uso:${usuario}:${hojeBrasil(agora)}`;
  const usadas = Number((await kv.get(chave)) ?? "0");
  if (usadas >= limite) return null;
  await kv.put(chave, String(usadas + 1), { expirationTtl: 60 * 60 * 48 });
  return limite - usadas - 1;
}

/** Devolve a foto ao saldo quando a análise falhou, para o usuário não perder a tentativa. */
export async function devolverFoto(kv: Contador, usuario: string, agora = new Date()): Promise<void> {
  const chave = `uso:${usuario}:${hojeBrasil(agora)}`;
  const usadas = Number((await kv.get(chave)) ?? "0");
  if (usadas > 0) await kv.put(chave, String(usadas - 1), { expirationTtl: 60 * 60 * 48 });
}
