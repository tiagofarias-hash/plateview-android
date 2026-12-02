// Produtos de marca (Open Food Facts) consultados pelo servidor, com memória compartilhada entre todos os usuários.

export interface Produto {
  nome: string;
  marca: string;
  codigo: string | null;
  kcal: number;
  proteinaG: number;
  carboidratoG: number;
  gorduraG: number;
  fibraG: number;
  sodioMg: number | null;
  porcaoG: number | null;
  origem: string;
  liquido: boolean;
}

export const VALIDADE_S = 30 * 24 * 60 * 60;
const CAMPOS = "code,product_name,product_name_pt,brands,nutriments,serving_quantity,serving_size,quantity";
const USER_AGENT = "PratoCerto/0.1 (servidor; app de registro alimentar)";
const LIQUIDO = /\d\s*(ml|cl|l)\b/i;

function num(v: unknown): number | null {
  if (typeof v === "number" && Number.isFinite(v)) return v;
  if (typeof v === "string") {
    const n = Number(v.replace(",", "."));
    return v.trim() !== "" && Number.isFinite(n) ? n : null;
  }
  return null;
}

function txt(v: unknown): string {
  return typeof v === "string" ? v.trim() : "";
}

/** Converte um produto do Open Food Facts. Devolve null se não tem nome ou calorias (não dá para usar). */
export function produtoDe(o: Record<string, unknown>): Produto | null {
  const nome = txt(o.product_name_pt) || txt(o.product_name);
  if (!nome) return null;
  const n = (o.nutriments ?? null) as Record<string, unknown> | null;
  if (!n || typeof n !== "object") return null;
  const kj = num(n["energy_100g"]);
  const kcal = num(n["energy-kcal_100g"]) ?? (kj != null ? kj / 4.184 : null);
  if (kcal == null || kcal < 0 || kcal > 900) return null;
  const sodioG = num(n["sodium_100g"]);
  const porcao = num(o.serving_quantity);
  return {
    nome,
    marca: txt(o.brands).split(",")[0].trim(),
    codigo: txt(o.code) || null,
    kcal,
    proteinaG: num(n["proteins_100g"]) ?? 0,
    carboidratoG: num(n["carbohydrates_100g"]) ?? 0,
    gorduraG: num(n["fat_100g"]) ?? 0,
    fibraG: num(n["fiber_100g"]) ?? 0,
    sodioMg: sodioG != null ? sodioG * 1000 : null,
    porcaoG: porcao != null && porcao > 0 ? porcao : null,
    origem: "Open Food Facts",
    liquido: LIQUIDO.test(`${txt(o.serving_size)} ${txt(o.quantity)}`),
  };
}

/** Lê a lista de uma busca: formato antigo (products) ou da busca nova (hits). */
export function produtosDaBusca(raiz: unknown): Produto[] {
  const r = (raiz ?? {}) as Record<string, unknown>;
  const lista = Array.isArray(r.products) ? r.products : Array.isArray(r.hits) ? r.hits : [];
  const vistos = new Set<string>();
  const saida: Produto[] = [];
  for (const item of lista) {
    const p = item && typeof item === "object" ? produtoDe(item as Record<string, unknown>) : null;
    if (!p) continue;
    const chave = p.codigo ?? `${p.marca}|${p.nome}`;
    if (vistos.has(chave)) continue;
    vistos.add(chave);
    saida.push(p);
  }
  return saida;
}

export function produtoDoCodigo(raiz: unknown): Produto | null {
  const r = (raiz ?? {}) as Record<string, unknown>;
  if (num(r.status) === 0) return null;
  const p = r.product;
  return p && typeof p === "object" ? produtoDe(p as Record<string, unknown>) : null;
}

/** Nome do produto quando ele existe na base mas sem calorias (não dá para usar, mas dá para avisar). */
export function nomeDoCodigo(raiz: unknown): string | null {
  const r = (raiz ?? {}) as Record<string, unknown>;
  if (num(r.status) === 0) return null;
  const p = r.product;
  if (!p || typeof p !== "object") return null;
  const o = p as Record<string, unknown>;
  const nome = txt(o.product_name_pt) || txt(o.product_name);
  if (!nome) return null;
  const marca = txt(o.brands).split(",")[0].trim();
  return marca && !nome.toLowerCase().includes(marca.toLowerCase()) ? `${nome} (${marca})` : nome;
}

export type Buscador = (url: string) => Promise<unknown>;

/** Busca real: tenta cada endereço até um responder. */
export const buscadorHttp: Buscador = async (url) => {
  const resp = await fetch(url, { headers: { "user-agent": USER_AGENT, accept: "application/json" }, signal: AbortSignal.timeout(8000) });
  if (!resp.ok) throw new Error(`openfoodfacts ${resp.status}`);
  return resp.json();
};

export function urlsDeBusca(q: string): string[] {
  const p = new URLSearchParams({
    search_terms: q, search_simple: "1", action: "process", json: "1", page_size: "24",
    sort_by: "unique_scans_n", lc: "pt", cc: "br", fields: CAMPOS,
  });
  const novo = new URLSearchParams({ q, page_size: "24", langs: "pt", fields: CAMPOS });
  return [
    `https://world.openfoodfacts.org/cgi/search.pl?${p}`,
    `https://search.openfoodfacts.org/search?${novo}`,
  ];
}

export function urlDoCodigo(codigo: string): string {
  return `https://world.openfoodfacts.org/api/v2/product/${codigo}.json?fields=${CAMPOS}`;
}

/** Endereços para tentar, em ordem: o principal, o do Brasil e o formato antigo. */
export function urlsDoCodigo(codigo: string): string[] {
  // Código americano (UPC-A, 12 dígitos): o Open Food Facts guarda com um zero na frente.
  if (codigo.length === 12) return [...urlsDoCodigo("0" + codigo), ...urlsBase(codigo)];
  return urlsBase(codigo);
}

function urlsBase(codigo: string): string[] {
  return [
    urlDoCodigo(codigo),
    `https://br.openfoodfacts.org/api/v2/product/${codigo}.json?fields=${CAMPOS}`,
    `https://world.openfoodfacts.org/api/v0/product/${codigo}.json`,
  ];
}

/** A memória é só um atalho: se ela falhar (limite, erro), a consulta segue sem ela. */
async function lerMemoria(kv: Cache, chave: string): Promise<string | null> {
  try { return await kv.get(chave); } catch { return null; }
}
async function guardarMemoria(kv: Cache, chave: string, valor: string): Promise<void> {
  try { await kv.put(chave, valor, { expirationTtl: VALIDADE_S }); } catch { /* sem memória, sem problema */ }
}

interface Cache {
  get(chave: string): Promise<string | null>;
  put(chave: string, valor: string, opcoes?: { expirationTtl: number }): Promise<void>;
}

async function tentar<T>(urls: string[], buscar: Buscador, ler: (raiz: unknown) => T): Promise<T> {
  let ultimo: unknown = new Error("sem_endereco");
  for (const u of urls) {
    try {
      return ler(await buscar(u));
    } catch (e) {
      ultimo = e;
    }
  }
  throw ultimo;
}

/** Busca por nome. Resultado fica 30 dias na memória do servidor (só guarda lista não vazia). */
export async function buscarProdutos(
  kv: Cache,
  q: string,
  buscar: Buscador = buscadorHttp,
): Promise<{ produtos: Produto[]; fonte: "memoria" | "openfoodfacts" }> {
  const consulta = q.trim().toLowerCase().replace(/\s+/g, " ").slice(0, 80);
  const chave = `prod:q:${consulta}`;
  const guardado = await lerMemoria(kv, chave);
  if (guardado) return { produtos: JSON.parse(guardado) as Produto[], fonte: "memoria" };
  const produtos = await tentar(urlsDeBusca(consulta), buscar, produtosDaBusca);
  if (produtos.length > 0) await guardarMemoria(kv, chave, JSON.stringify(produtos));
  return { produtos, fonte: "openfoodfacts" };
}

/** Busca por código de barras. Produto achado fica 30 dias na memória. [nome] vem quando o produto existe mas sem tabela. */
export async function buscarPorCodigo(
  kv: Cache,
  codigo: string,
  buscar: Buscador = buscadorHttp,
): Promise<{ produto: Produto | null; nome?: string | null; fonte: "memoria" | "openfoodfacts" }> {
  const limpo = codigo.replace(/\D/g, "");
  if (limpo.length < 8 || limpo.length > 14) return { produto: null, fonte: "openfoodfacts" };
  const chave = `prod:c:${limpo}`;
  const guardado = await lerMemoria(kv, chave);
  if (guardado) return { produto: JSON.parse(guardado) as Produto, fonte: "memoria" };
  // Segue para o próximo endereço enquanto não achar um produto usável; só falha se nenhum respondeu.
  let produto: Produto | null = null;
  let nome: string | null = null;
  let respondeu = false;
  let ultimoErro: unknown = new Error("sem_endereco");
  for (const u of urlsDoCodigo(limpo)) {
    try {
      const raiz = await buscar(u);
      respondeu = true;
      produto = produtoDoCodigo(raiz);
      if (produto) break;
      nome = nome ?? nomeDoCodigo(raiz);
    } catch (e) {
      ultimoErro = e;
    }
  }
  if (!produto && !respondeu) throw ultimoErro;
  if (produto) await guardarMemoria(kv, chave, JSON.stringify(produto));
  return { produto, nome, fonte: "openfoodfacts" };
}
