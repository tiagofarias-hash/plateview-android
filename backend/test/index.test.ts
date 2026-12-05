import { describe, expect, it } from "vitest";
import { tratar, consultaComCache, type Env, type Dependencias } from "../src/index";
import { interpretar, type Assinatura } from "../src/play";
import { hojeBrasil, consumirFoto } from "../src/limite";
import { limparResposta, ErroAnalise } from "../src/analise";
import { casarRede } from "../src/casarRedes";
import { IDS_REDES, LISTA_REDES } from "../src/redes";
import { ALIMENTOS, LISTA_TACO } from "../src/taco";

function kvFalso() {
  const m = new Map<string, string>();
  return { m, get: async (k: string) => m.get(k) ?? null, put: async (k: string, v: string) => void m.set(k, v) };
}

function env(kv = kvFalso()): Env {
  return { ANTHROPIC_API_KEY: "x", PLAY_CONTA_SERVICO: "{}", PLAY_PACOTE: "br.com.plateview.app", LIMITE_DIARIO: "2", USO: kv as unknown as KVNamespace };
}

const respostaOk = {
  eh_comida: true,
  itens: [{ taco_id: 3, nome: "Arroz branco", base: "", gramas: 150, confianca: "alta" as const }],
  observacao: "",
};

function deps(over: Partial<Dependencias> = {}): Dependencias {
  return {
    consultarAssinatura: async (t): Promise<Assinatura> =>
      t === "comprovante-ativo"
        ? { estado: "ativa", temAcesso: true, expiraEm: null, plano: "mensal" }
        : { estado: "suspensa", temAcesso: false, expiraEm: null, plano: "mensal" },
    analisarFoto: async () => respostaOk,
    ...over,
  };
}

function pedido(corpo: unknown, comprovante = "comprovante-ativo") {
  return new Request("https://api/v1/analisar", {
    method: "POST",
    headers: { "x-comprovante": comprovante, "content-type": "application/json" },
    body: JSON.stringify(corpo),
  });
}

const fotoValida = { imagem_base64: "AAAA", tipo: "image/jpeg" };

describe("POST /v1/analisar", () => {
  it("exige assinatura com acesso", async () => {
    const r = await tratar(pedido(fotoValida, "comprovante-suspenso"), env(), deps());
    expect(r.status).toBe(402);
    expect(await r.json()).toMatchObject({ erro: "sem_assinatura", estado: "suspensa" });
    const sem = await tratar(pedido(fotoValida, ""), env(), deps());
    expect(sem.status).toBe(402);
  });

  it("valida o corpo", async () => {
    const r = await tratar(pedido({ imagem_base64: "AAAA", tipo: "image/gif" }), env(), deps());
    expect(r.status).toBe(400);
  });

  it("devolve itens e saldo, e bloqueia ao passar do limite diário", async () => {
    const e = env();
    const r1 = await tratar(pedido(fotoValida), e, deps());
    expect(r1.status).toBe(200);
    expect(await r1.json()).toMatchObject({ itens: [{ taco_id: 3 }], fotos_restantes_hoje: 1 });
    expect((await tratar(pedido(fotoValida), e, deps())).status).toBe(200);
    const r3 = await tratar(pedido(fotoValida), e, deps());
    expect(r3.status).toBe(429);
  });

  it("repassa a descrição da pessoa, limpa e curta, para reanalisar", async () => {
    let recebida: string | undefined = "nao chamou";
    const d = deps({ analisarFoto: async (_i, _t, descricao) => { recebida = descricao; return respostaOk; } });
    await tratar(pedido({ ...fotoValida, descricao: "  pastel de maçã\n e canela <script>" }), env(), d);
    expect(recebida).toBe("pastel de maçã e canela script");
    await tratar(pedido(fotoValida), env(), d);
    expect(recebida).toBeUndefined();
  });

  it("devolve a foto ao saldo quando a análise falha", async () => {
    const kv = kvFalso();
    const e = env(kv);
    const falha = deps({ analisarFoto: async () => { throw new ErroAnalise("recusada", "x"); } });
    expect((await tratar(pedido(fotoValida), e, falha)).status).toBe(422);
    expect([...kv.m.values()]).toEqual(["0"]);
    const erroRede = deps({ analisarFoto: async () => { throw new Error("rede"); } });
    expect((await tratar(pedido(fotoValida), e, erroRede)).status).toBe(502);
    expect([...kv.m.values()]).toEqual(["0"]);
  });
});

describe("limite diário", () => {
  it("vira o dia no horário de Brasília, não em UTC", () => {
    // 01:00 UTC de 1/dez = 22:00 de 30/nov em Brasília
    expect(hojeBrasil(new Date("2026-12-01T01:00:00Z"))).toBe("2026-11-30");
    expect(hojeBrasil(new Date("2026-12-01T03:30:00Z"))).toBe("2026-12-01");
  });

  it("conta por usuário", async () => {
    const kv = kvFalso();
    expect(await consumirFoto(kv, "a", 1)).toBe(0);
    expect(await consumirFoto(kv, "a", 1)).toBeNull();
    expect(await consumirFoto(kv, "b", 1)).toBe(0);
  });
});

describe("limparResposta", () => {
  it("aceita ids dos extras (ex.: pastel de maçã com canela)", () => {
    const r = limparResposta({
      eh_comida: true,
      observacao: "",
      itens: [{ taco_id: 1341, nome: "Pastel de maçã com canela", base: "", gramas: 90, confianca: "media" }],
    });
    expect(r.itens[0].taco_id).toBe(1341);
  });

  it("anula ids fora da TACO, arredonda e limita porções", () => {
    const r = limparResposta({
      eh_comida: true,
      observacao: "",
      itens: [
        { taco_id: 99999, nome: "X", base: "", gramas: 80.6, confianca: "baixa" },
        { taco_id: 3, nome: "Arroz", base: "", gramas: 5000, confianca: "alta" },
        { taco_id: 3, nome: "Nada", base: "", gramas: 0, confianca: "alta" },
      ],
    });
    expect(r.itens).toEqual([
      { taco_id: null, nome: "X", base: "", gramas: 81, confianca: "baixa" },
      { taco_id: 3, nome: "Arroz", base: "", gramas: 2000, confianca: "alta" },
    ]);
  });
});

describe("itens de redes de fast-food", () => {
  it("casa o nome com o cardápio oficial e usa o peso oficial quando a estimativa é próxima", () => {
    const r = limparResposta({
      eh_comida: true,
      observacao: "",
      itens: [
        { taco_id: null, nome: "Big Bob (Bob's)", base: "", gramas: 220, confianca: "media" },
        { taco_id: null, nome: "Coxa crocante KFC", base: "", gramas: 200, confianca: "baixa" },
        { taco_id: null, nome: "Arroz branco", base: "", gramas: 100, confianca: "alta" },
      ],
    });
    expect(IDS_REDES.has(r.itens[0].taco_id as number)).toBe(true);
    expect(r.itens[0].gramas).toBe(233);
    expect(IDS_REDES.has(r.itens[1].taco_id as number)).toBe(true);
    expect(r.itens[1].gramas).toBe(200);
    expect(r.itens[2].taco_id).toBeNull();
  });

  it("não inventa item quando a rede é citada mas o produto não existe no cardápio", () => {
    expect(casarRede("Pizza napolitana do KFC")).toBeNull();
    expect(casarRede("Hambúrguer artesanal")).toBeNull();
  });

  it("tem as 6 redes com ids únicos", () => {
    const linhas = LISTA_REDES.split("\n");
    expect(new Set(linhas.map((l) => l.split("|")[0])).size).toBe(linhas.length);
    expect(new Set(linhas.map((l) => l.split("|")[1]))).toEqual(new Set(["McDonald's", "Burger King", "KFC", "Bob's", "Habib's", "Giraffas"]));
  });
});

describe("tabela TACO", () => {
  it("tem os 597 alimentos com ids únicos", () => {
    expect(ALIMENTOS).toHaveLength(597);
    expect(new Set(ALIMENTOS.map((a) => a.id)).size).toBe(597);
    expect(LISTA_TACO.split("\n")[2]).toBe("3|Arroz, tipo 1, cozido");
  });
});

describe("interpretar assinatura do Google Play", () => {
  const agora = new Date("2026-12-10T12:00:00Z");
  const futuro = "2027-01-10T12:00:00Z";
  const passado = "2026-12-01T12:00:00Z";
  const item = (extra: object = {}) => ({ expiryTime: futuro, autoRenewingPlan: { autoRenewEnabled: true }, offerDetails: { basePlanId: "mensal" }, ...extra });

  it.each([
    ["ativa", { subscriptionState: "SUBSCRIPTION_STATE_ACTIVE", startTime: "2026-10-01T00:00:00Z", lineItems: [item()] }, true],
    ["teste", { subscriptionState: "SUBSCRIPTION_STATE_ACTIVE", startTime: "2026-12-08T00:00:00Z", lineItems: [item({ offerDetails: { basePlanId: "anual", offerId: "teste-7-dias" } })] }, true],
    ["cancelada", { subscriptionState: "SUBSCRIPTION_STATE_CANCELED", lineItems: [item()] }, true],
    ["cancelada", { subscriptionState: "SUBSCRIPTION_STATE_ACTIVE", lineItems: [item({ autoRenewingPlan: { autoRenewEnabled: false } })] }, true],
    ["expirada", { subscriptionState: "SUBSCRIPTION_STATE_CANCELED", lineItems: [item({ expiryTime: passado })] }, false],
    ["problema_pagamento", { subscriptionState: "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", lineItems: [item()] }, true],
    ["suspensa", { subscriptionState: "SUBSCRIPTION_STATE_ON_HOLD", lineItems: [item({ expiryTime: passado })] }, false],
    ["pausada", { subscriptionState: "SUBSCRIPTION_STATE_PAUSED", lineItems: [item()] }, false],
    ["pendente", { subscriptionState: "SUBSCRIPTION_STATE_PENDING", lineItems: [item()] }, false],
    ["expirada", { subscriptionState: "SUBSCRIPTION_STATE_EXPIRED", lineItems: [item({ expiryTime: passado })] }, false],
    ["sem_assinatura", {}, false],
  ])("%s", (estado, compra, acesso) => {
    const a = interpretar(compra, agora);
    expect(a.estado).toBe(estado);
    expect(a.temAcesso).toBe(acesso);
  });

  it("teste grátis vira ativa depois de 7 dias", () => {
    const compra = { subscriptionState: "SUBSCRIPTION_STATE_ACTIVE", startTime: "2026-12-01T00:00:00Z", lineItems: [item({ offerDetails: { basePlanId: "mensal", offerId: "teste-7-dias" } })] };
    expect(interpretar(compra, agora).estado).toBe("ativa");
  });
});

describe("cache da assinatura", () => {
  it("pergunta ao Google uma vez e reaproveita", async () => {
    let chamadas = 0;
    const e = env();
    const consultar = consultaComCache(e, async () => {
      chamadas++;
      return { estado: "ativa", temAcesso: true, expiraEm: null, plano: "mensal" };
    });
    await consultar("token-x");
    await consultar("token-x");
    expect(chamadas).toBe(1);
  });
});

import { normalizarRotulo } from "../src/rotulo";

describe("rótulo", () => {
  const bruto = {
    tem_tabela: true, nome: "Lasanha", marca: "Sadia", base_g: 200, porcao_g: 200,
    kcal: 300, proteina_g: 14, carboidrato_g: 36, gordura_g: 10, fibra_g: 2, sodio_mg: 900,
  };

  it("converte a porção para 100 g", () => {
    const r = normalizarRotulo(bruto);
    expect(r).toMatchObject({ tem_tabela: true, kcal_100g: 150, proteina_100g: 7, carboidrato_100g: 18, gordura_100g: 5, sodio_mg_100g: 450 });
  });

  it("sem tabela legível devolve vazio", () => {
    expect(normalizarRotulo({ ...bruto, tem_tabela: false }).tem_tabela).toBe(false);
    expect(normalizarRotulo({ ...bruto, base_g: 0 }).tem_tabela).toBe(false);
  });

  it("rota /v1/rotulo usa a leitura e devolve a foto se não achar tabela", async () => {
    const e = env();
    const req = new Request("https://api/v1/rotulo", {
      method: "POST",
      headers: { "x-comprovante": "comprovante-ativo", "content-type": "application/json" },
      body: JSON.stringify({ imagem_base64: "AAAA", tipo: "image/jpeg" }),
    });
    const r = await tratar(req, e, deps({ lerRotulo: async () => normalizarRotulo({ ...bruto, tem_tabela: false }) }));
    expect(r.status).toBe(200);
    expect(await r.json()).toMatchObject({ tem_tabela: false, fotos_restantes_hoje: 2 });
  });
});

import { produtosDaBusca, produtoDoCodigo, buscarProdutos, buscarPorCodigo } from "../src/produtos";

describe("produtos de marca", () => {
  const busca = {
    products: [
      { code: "789", product_name: "Lasanha bolonhesa", brands: "Sadia,Perdigão", serving_quantity: "300", serving_size: "300 g",
        nutriments: { "energy-kcal_100g": 146, proteins_100g: 6.2, carbohydrates_100g: 17.5, fat_100g: 5.4, sodium_100g: 0.35 } },
      { code: "1", product_name: "Sem calorias", nutriments: {} },
      { code: "3", product_name: "Suco de uva", serving_size: "200 ml", nutriments: { energy_100g: 251, "proteins_100g": "0,5" } },
    ],
  };

  it("lê produtos, ignora os sem calorias e reconhece bebida", () => {
    const r = produtosDaBusca(busca);
    expect(r.map((p) => p.nome)).toEqual(["Lasanha bolonhesa", "Suco de uva"]);
    expect(r[0]).toMatchObject({ marca: "Sadia", kcal: 146, sodioMg: 350, porcaoG: 300, liquido: false });
    expect(r[1]).toMatchObject({ liquido: true, proteinaG: 0.5 });
    expect(r[1].kcal).toBeCloseTo(60, 0);
  });

  it("lê também o formato da busca nova (hits) e produto por código", () => {
    expect(produtosDaBusca({ hits: busca.products }).length).toBe(2);
    expect(produtoDoCodigo({ status: 0 })).toBeNull();
    expect(produtoDoCodigo({ status: 1, product: busca.products[0] })?.nome).toBe("Lasanha bolonhesa");
  });

  it("guarda a busca na memória e só vai ao site uma vez", async () => {
    const kv = kvFalso();
    let idas = 0;
    const falso = async () => { idas++; return busca; };
    const a = await buscarProdutos(kv as never, "Lasanha  Sadia", falso);
    const b = await buscarProdutos(kv as never, "lasanha sadia", falso);
    expect(a.fonte).toBe("openfoodfacts");
    expect(b.fonte).toBe("memoria");
    expect(idas).toBe(1);
  });

  it("tenta o segundo endereço se o primeiro falhar, e não guarda lista vazia", async () => {
    const kv = kvFalso();
    let n = 0;
    const falso = async () => { if (n++ === 0) throw new Error("fora do ar"); return { hits: [] }; };
    const r = await buscarProdutos(kv as never, "nada", falso);
    expect(r.produtos).toEqual([]);
    expect(n).toBe(2);
    expect(kv.m.size).toBe(0);
  });

  it("rotas exigem assinatura e devolvem 502 se o site cair", async () => {
    const req = (caminho: string, comp = "comprovante-ativo") =>
      new Request(`https://api${caminho}`, { headers: { "x-comprovante": comp } });
    const e = env();
    expect((await tratar(req("/v1/produtos?q=leite", "comprovante-suspenso"), e, deps())).status).toBe(402);
    expect((await tratar(req("/v1/produtos?q=le"), e, deps())).status).toBe(400);
    const ok = await tratar(req("/v1/produtos?q=lasanha"), e, deps({ buscadorProdutos: async () => busca }));
    expect(ok.status).toBe(200);
    expect(((await ok.json()) as { produtos: unknown[] }).produtos.length).toBe(2);
    const fora = await tratar(req("/v1/produtos?q=outro"), e, deps({ buscadorProdutos: async () => { throw new Error("x"); } }));
    expect(fora.status).toBe(502);
    const cod = await tratar(req("/v1/produto?codigo=7891234567890"), e, deps({ buscadorProdutos: async () => ({ status: 1, product: busca.products[0] }) }));
    expect(cod.status).toBe(200);
    const sem = await tratar(req("/v1/produto?codigo=7891234567891"), e, deps({ buscadorProdutos: async () => ({ status: 0 }) }));
    expect(sem.status).toBe(404);
    expect((await buscarPorCodigo(kvFalso() as never, "123", async () => busca)).produto).toBeNull();
  });

  it("produto sem calorias devolve o nome, e a memória quebrada não derruba a consulta", async () => {
    const semTabela = { status: 1, product: { code: "7891025113874", product_name: "Fortini complete baunilha 800g", brands: "Danone" } };
    const r = await buscarPorCodigo(kvFalso() as never, "7891025113874", async () => semTabela);
    expect(r.produto).toBeNull();
    expect(r.nome).toBe("Fortini complete baunilha 800g (Danone)");
    const quebrada = { get: async () => { throw new Error("limite"); }, put: async () => { throw new Error("limite"); } };
    const ok = await buscarPorCodigo(quebrada as never, "7891234567890", async () => ({ status: 1, product: busca.products[0] }));
    expect(ok.produto).not.toBeNull();
  });

  it("política de privacidade abre sem login", async () => {
    const r = await tratar(new Request("https://api/privacidade"), env(), deps());
    expect(r.status).toBe(200);
    expect(r.headers.get("content-type")).toContain("text/html");
    const t = await r.text();
    expect(t).toContain("Política de Privacidade do PlateView");
    expect(t).toContain("contato@plateview.com.br");
  });

  it("código de 12 dígitos é procurado com e sem zero na frente", async () => {
    const vistos: string[] = [];
    const r = await buscarPorCodigo(kvFalso() as never, "047565434758", async (u) => {
      vistos.push(u);
      return u.includes("/0047565434758") ? { status: 0 } : { status: 1, product: busca.products[0] };
    });
    expect(r.produto).not.toBeNull();
    expect(vistos.length).toBeGreaterThan(1);
  });
});

describe("relatórios de erro", () => {
  function relatorio(corpo: unknown, comprovante = "comprovante-ativo") {
    return new Request("https://api/v1/erros", {
      method: "POST",
      headers: { "x-comprovante": comprovante, "content-type": "application/json" },
      body: JSON.stringify(corpo),
    });
  }

  it("registra o relatório do app, cortando o tamanho", async () => {
    const vistos: unknown[] = [];
    const d = deps({ erros: { registrar: async (r) => void vistos.push(r) } });
    const r = await tratar(relatorio({ tipo: "erro_servidor", mensagem: "x".repeat(900), tela: "foto do prato", versao: "0.1.0 (47)", aparelho: "SM-A546E", extra: "ignorado" }), env(), d);
    expect(r.status).toBe(200);
    expect(vistos).toHaveLength(1);
    expect(vistos[0]).toMatchObject({ origem: "app", tipo: "erro_servidor", tela: "foto do prato", aparelho: "SM-A546E" });
    expect((vistos[0] as { mensagem: string }).mensagem.length).toBe(400);
    expect(vistos[0]).not.toHaveProperty("extra");
  });

  it("exige comprovante e corpo válido", async () => {
    const d = deps({ erros: { registrar: async () => {} } });
    expect((await tratar(relatorio({ tipo: "a", mensagem: "b" }, ""), env(), d)).status).toBe(402);
    expect((await tratar(relatorio({ tipo: "", mensagem: "b" }), env(), d)).status).toBe(400);
  });

  it("anota falha do servidor sem atrapalhar a resposta", async () => {
    const vistos: { tipo: string }[] = [];
    const d = deps({
      analisarFoto: async () => { throw new Error("modelo fora do ar"); },
      erros: { registrar: async (r) => void vistos.push(r) },
    });
    const r = await tratar(pedido(fotoValida), env(), d);
    expect(r.status).toBe(502);
    expect(vistos).toMatchObject([{ tipo: "falha_analise" }]);
    const quebrado = deps({ analisarFoto: async () => { throw new Error("x"); }, erros: { registrar: async () => { throw new Error("banco caiu"); } } });
    expect((await tratar(pedido(fotoValida), env(), quebrado)).status).toBe(502);
  });
});
