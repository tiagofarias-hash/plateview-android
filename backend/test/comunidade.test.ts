import { describe, expect, it } from "vitest";
import { tratar, type Env, type Dependencias } from "../src/index";
import type { Assinatura } from "../src/play";
import {
  aplicarFatores, fatorDe, limparCorrecoes, logRazao, palavrasDaBusca, normalizar, MINIMO_CORRECOES,
  type Comunidade, type Correcao,
} from "../src/comunidade";
import type { Produto } from "../src/produtos";

function kvFalso() {
  const m = new Map<string, string>();
  return { get: async (k: string) => m.get(k) ?? null, put: async (k: string, v: string) => void m.set(k, v) };
}
const env = { ANTHROPIC_API_KEY: "x", PLAY_CONTA_SERVICO: "{}", PLAY_PACOTE: "p", LIMITE_DIARIO: "5", USO: kvFalso() as unknown as KVNamespace } as Env;

/** Comunidade em memória, igual à do D1. */
function comunidadeFalsa() {
  const envios = new Set<string>();
  const correcoes = new Map<number, { n: number; soma: number }>();
  const produtos = new Map<string, { p: Produto; usos: number }>();
  const c: Comunidade = {
    async registrarCorrecoes(u, d, itens: Correcao[]) {
      if (envios.has(u + d)) return false;
      envios.add(u + d);
      for (const i of itens) {
        const a = correcoes.get(i.taco_id) ?? { n: 0, soma: 0 };
        correcoes.set(i.taco_id, { n: a.n + 1, soma: a.soma + logRazao(i) });
      }
      return true;
    },
    async fatores(ids) {
      const m = new Map<number, number>();
      for (const id of ids) {
        const a = correcoes.get(id);
        const f = a ? fatorDe(a.n, a.soma) : null;
        if (f != null) m.set(id, f);
      }
      return m;
    },
    async produto(codigo) {
      return produtos.get(codigo)?.p ?? null;
    },
    async salvarProduto(p) {
      const a = produtos.get(p.codigo!);
      produtos.set(p.codigo!, { p, usos: (a?.usos ?? 0) + 1 });
    },
    async buscar(q) {
      const ps = palavrasDaBusca(q);
      return [...produtos.values()]
        .filter((x) => ps.every((w) => normalizar(`${x.p.nome} ${x.p.marca}`).includes(w)))
        .sort((a, b) => b.usos - a.usos)
        .map((x) => x.p);
    },
  };
  return { c, correcoes, produtos };
}

const ativa: Assinatura = { estado: "ativa", temAcesso: true, expiraEm: null, plano: "mensal" };
const parmalat: Produto = {
  nome: "Leite semidesnatado", marca: "Parmalat", codigo: "7891025101234", kcal: 42, proteinaG: 3, carboidratoG: 4.6,
  gorduraG: 1.2, fibraG: 0, sodioMg: 60, porcaoG: 200, origem: "Open Food Facts", liquido: true,
};

function deps(com: Comunidade, over: Partial<Dependencias> = {}): Dependencias {
  return {
    consultarAssinatura: async (t) => (t.startsWith("comprovante") ? ativa : { ...ativa, temAcesso: false }),
    analisarFoto: async () => ({ eh_comida: true, itens: [{ taco_id: 182, nome: "Banana", base: "", gramas: 90, confianca: "media" as const }], observacao: "" }),
    ...over,
    comunidade: com,
  };
}

const get = (caminho: string, tk = "comprovante-1") => new Request(`https://api${caminho}`, { headers: { "x-comprovante": tk } });
const post = (caminho: string, corpo: unknown, tk = "comprovante-1") =>
  new Request(`https://api${caminho}`, { method: "POST", headers: { "x-comprovante": tk }, body: JSON.stringify(corpo) });

describe("correções de peso", () => {
  it("limpa correções absurdas e repetidas", () => {
    expect(
      limparCorrecoes([
        { taco_id: 182, bruto: 90, final: 41 },
        { taco_id: 182, bruto: 90, final: 10 },
        { taco_id: 5, bruto: 1, final: 10 },
        { taco_id: "x", bruto: 90, final: 41 },
        null,
      ]),
    ).toEqual([{ taco_id: 182, bruto: 90, final: 41 }]);
    expect(limparCorrecoes("nada")).toEqual([]);
  });

  it("só ajusta depois de correções suficientes e com limite", () => {
    expect(fatorDe(MINIMO_CORRECOES - 1, -10)).toBeNull();
    expect(fatorDe(MINIMO_CORRECOES, MINIMO_CORRECOES * Math.log(0.5))).toBe(0.6);
    expect(fatorDe(MINIMO_CORRECOES, 0)).toBe(1);
    expect(aplicarFatores([{ taco_id: 1, gramas: 90 }, { taco_id: null, gramas: 50 }], new Map([[1, 0.5]]))).toEqual([
      { taco_id: 1, gramas: 45 },
      { taco_id: null, gramas: 50 },
    ]);
  });

  it("depois de 20 pessoas corrigirem a banana, a foto de todo mundo já vem ajustada", async () => {
    const { c } = comunidadeFalsa();
    for (let i = 0; i < 20; i++) {
      const r = await tratar(post("/v1/correcoes", { itens: [{ taco_id: 182, bruto: 90, final: 45 }] }, `comprovante-${i}`), env, deps(c));
      expect(await r.json()).toEqual({ ok: true, aceitos: 1 });
    }
    // A mesma pessoa não conta duas vezes no dia.
    const repetido = await tratar(post("/v1/correcoes", { itens: [{ taco_id: 182, bruto: 90, final: 45 }] }, "comprovante-0"), env, deps(c));
    expect(await repetido.json()).toEqual({ ok: true, aceitos: 0 });
    const foto = await tratar(post("/v1/analisar", { imagem_base64: "abc", tipo: "image/jpeg" }, "comprovante-x"), env, deps(c));
    const corpo = (await foto.json()) as { itens: { gramas: number }[] };
    expect(corpo.itens[0].gramas).toBe(54); // 90 g × 0,6 (limite de 40%)
  });

  it("sem assinatura não aceita correções", async () => {
    const { c } = comunidadeFalsa();
    const r = await tratar(post("/v1/correcoes", { itens: [] }, "sem"), env, deps(c));
    expect(r.status).toBe(402);
  });
});

describe("produtos escaneados pela comunidade", () => {
  it("produto escaneado por um usuário aparece na busca por nome de outro, mesmo com o site fora", async () => {
    const { c } = comunidadeFalsa();
    const off = async () => ({ status: 1, product: { code: parmalat.codigo, product_name: parmalat.nome, brands: "Parmalat", nutriments: { "energy-kcal_100g": 42 } } });
    const r1 = await tratar(get(`/v1/produto?codigo=${parmalat.codigo}`), env, deps(c, { buscadorProdutos: off }));
    expect(r1.status).toBe(200);
    const fora = async () => {
      throw new Error("fora do ar");
    };
    const r2 = await tratar(get("/v1/produtos?q=leite parmalat", "comprovante-2"), env, deps(c, { buscadorProdutos: fora }));
    const corpo = (await r2.json()) as { produtos: Produto[]; fonte: string };
    expect(corpo.fonte).toBe("comunidade");
    expect(corpo.produtos[0].marca).toBe("Parmalat");
  });

  it("rótulo fotografado com o código fica para o próximo que escanear", async () => {
    const { c } = comunidadeFalsa();
    const lerRotulo = async () => ({
      tem_tabela: true, nome: "Iogurte natural", marca: "Fazenda", porcao_g: 170, kcal_100g: 60, proteina_100g: 4,
      carboidrato_100g: 5, gordura_100g: 3, fibra_100g: 0, sodio_mg_100g: 50,
    });
    const r = await tratar(post("/v1/rotulo?codigo=7890000000017", { imagem_base64: "abc", tipo: "image/jpeg" }), env, deps(c, { lerRotulo }));
    expect(r.status).toBe(200);
    const nada = async () => ({ status: 0 });
    const r2 = await tratar(get("/v1/produto?codigo=7890000000017", "comprovante-2"), env, deps(c, { buscadorProdutos: nada }));
    const corpo = (await r2.json()) as { produto: Produto; fonte: string };
    expect(corpo.fonte).toBe("comunidade");
    expect(corpo.produto.nome).toBe("Iogurte natural");
  });
});
