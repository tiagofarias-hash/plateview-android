import Anthropic from "@anthropic-ai/sdk";
import { analisarFoto, ErroAnalise, type TipoImagem } from "./analise";
import { consumirFoto, devolverFoto } from "./limite";
import { lerRotulo, type Rotulo } from "./rotulo";
import { buscarPorCodigo, buscarProdutos, type Buscador } from "./produtos";
import { cacheD1 } from "./cacheD1";
import { PAGINA_PRIVACIDADE } from "./privacidade";
import { aplicarFatores, comunidadeD1, limparCorrecoes, type Comunidade } from "./comunidade";
import { hojeBrasil } from "./limite";
import type { Produto } from "./produtos";
import { aparelhoValido, lerFichaDeCodigo, normalizarCodigo, resgatarCodigo, verificarCodigo } from "./codigos";
import { errosD1, limparRelatorio, type RegistroErros } from "./erros";
import { buscarCompra, interpretar, type Assinatura, type ContaServico } from "./play";

export interface Env {
  ANTHROPIC_API_KEY: string;
  /** JSON da conta de serviço do Google Cloud com acesso ao app no Play Console (segredo). */
  PLAY_CONTA_SERVICO: string;
  PLAY_PACOTE: string;
  /** Opcional: chave de teste que libera a análise sem assinatura real. Não definir em produção. */
  CHAVE_TESTE?: string;
  LIMITE_DIARIO: string;
  USO: KVNamespace;
  /** Banco D1 com o que vem de todos os usuários (correções de peso e produtos escaneados). Opcional. */
  BANCO?: D1Database;
  /** Chave do Resend para os alertas por e-mail (segredo). Opcional. */
  RESEND_CHAVE?: string;
  /** E-mail que recebe os alertas. */
  ALERTA_EMAIL?: string;
}

const TIPOS: TipoImagem[] = ["image/jpeg", "image/png", "image/webp"];
// ~5 MB em base64. O app já reduz a foto para ~1024 px antes de enviar.
const TAMANHO_MAXIMO_BASE64 = 7_000_000;
// Quanto tempo guardamos a resposta do Google Play antes de perguntar de novo.
const CACHE_ASSINATURA_S = 10 * 60;

function json(corpo: unknown, status = 200): Response {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

/** Identificador estável e anônimo do assinante (hash do comprovante do Google Play). */
export async function idDoComprovante(token: string): Promise<string> {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(token));
  return [...new Uint8Array(bytes)].slice(0, 16).map((b) => b.toString(16).padStart(2, "0")).join("");
}

export interface Dependencias {
  consultarAssinatura: (purchaseToken: string) => Promise<Assinatura>;
  analisarFoto: (imagem: string, tipo: TipoImagem, descricao?: string) => ReturnType<typeof analisarFoto>;
  /** Lê a tabela nutricional de uma embalagem (foto do rótulo). */
  lerRotulo?: (imagem: string, tipo: TipoImagem) => Promise<Rotulo>;
  /** Como falar com o Open Food Facts; nos testes é trocado por um falso. */
  buscadorProdutos?: Buscador;
  /** Aprendizado coletivo; sem ele, o servidor funciona igual, só não aprende. */
  comunidade?: Comunidade;
  /** Registro de erros e alertas; sem ele, só vai para o log. */
  erros?: RegistroErros;
  /** Resgate de códigos de acesso gratuito; sem ele, o endpoint responde que não está disponível. */
  resgatarCodigo?: (codigo: string, aparelho: string) => ReturnType<typeof resgatarCodigo>;
}

/** Nunca deixa uma falha do aprendizado coletivo atrapalhar o pedido principal. */
async function semFalhar<T>(f: () => Promise<T>, padrao: T): Promise<T> {
  try {
    return await f();
  } catch (e) {
    console.error("falha na comunidade", e instanceof Error ? e.message : "erro desconhecido");
    return padrao;
  }
}

/** Anota um erro do servidor sem nunca atrapalhar a resposta. */
async function anotarErro(deps: Dependencias, tipo: string, e: unknown, tela: string): Promise<void> {
  if (!deps.erros) return;
  const mensagem = e instanceof Error ? e.message : "erro desconhecido";
  await semFalhar(() => deps.erros!.registrar({ origem: "servidor", tipo, mensagem: mensagem || tipo, tela }), undefined);
}

function codigoValido(c: string | null | undefined): string | null {
  const limpo = (c ?? "").replace(/\D/g, "");
  return limpo.length >= 8 && limpo.length <= 14 ? limpo : null;
}

function comprovante(req: Request): string | null {
  const t = req.headers.get("x-comprovante")?.trim();
  return t && t.length > 10 && t.length < 4096 ? t : null;
}

export async function tratar(req: Request, env: Env, deps: Dependencias): Promise<Response> {
  const url = new URL(req.url);
  if (req.method === "GET" && url.pathname === "/v1/saude") return json({ ok: true });
  // Política de privacidade pública (endereço pedido pelo Google Play).
  if (req.method === "GET" && url.pathname === "/privacidade") {
    return new Response(PAGINA_PRIVACIDADE, { headers: { "content-type": "text/html; charset=utf-8", "cache-control": "public, max-age=3600" } });
  }

  // Código de acesso gratuito (testadores, família). Prende o código a este aparelho.
  if (req.method === "POST" && url.pathname === "/v1/codigo") {
    let corpo: { codigo?: unknown; aparelho?: unknown };
    try {
      corpo = await req.json();
    } catch {
      return json({ erro: "corpo_invalido" }, 400);
    }
    const codigo = normalizarCodigo(corpo.codigo);
    const aparelho = aparelhoValido(corpo.aparelho);
    if (!codigo || !aparelho) return json({ erro: "codigo_invalido", mensagem: "Esse código não parece certo. Confira e digite de novo." }, 400);
    if (!deps.resgatarCodigo) return json({ erro: "indisponivel", mensagem: "Códigos indisponíveis no momento. Tente mais tarde." }, 503);
    const r = await deps.resgatarCodigo(codigo, aparelho);
    if (!r.ok) {
      const mensagens = {
        invalido: "Código não encontrado. Confira e digite de novo.",
        em_uso: "Esse código já está em uso em outro aparelho.",
        cancelado: "Esse código foi cancelado. Fale com quem te enviou.",
        expirado: "Esse código já venceu. Fale com quem te enviou.",
      };
      return json({ erro: r.motivo, mensagem: mensagens[r.motivo] }, 403);
    }
    return json({ ...r.assinatura, comprovante: `codigo:${codigo}:${aparelho}` });
  }

  if (req.method === "POST" && url.pathname === "/v1/assinatura") {
    const token = comprovante(req);
    if (!token) return json({ estado: "sem_assinatura", temAcesso: false, expiraEm: null, plano: null });
    return json(await deps.consultarAssinatura(token));
  }

  // Produtos de marca: o servidor consulta o Open Food Facts e guarda por 30 dias para todos.
  if (req.method === "GET" && (url.pathname === "/v1/produtos" || url.pathname === "/v1/produto")) {
    const tk = comprovante(req);
    const ass = tk ? await deps.consultarAssinatura(tk) : null;
    if (!tk || !ass?.temAcesso) return json({ erro: "sem_assinatura", mensagem: "Assine para buscar produtos." }, 402);
    const com = deps.comunidade;
    if (url.pathname === "/v1/produtos") {
      const q = url.searchParams.get("q") ?? "";
      if (q.trim().length < 3) return json({ erro: "consulta_curta" }, 400);
      // Primeiro o que outros usuários já escanearam (mais usados antes), depois o Open Food Facts.
      const daComunidade = com ? await semFalhar(() => com.buscar(q), [] as Produto[]) : [];
      try {
        const r = await buscarProdutos(env.USO, q, deps.buscadorProdutos);
        const vistos = new Set(daComunidade.map((p) => p.codigo).filter(Boolean));
        const produtos = [...daComunidade, ...r.produtos.filter((p) => !p.codigo || !vistos.has(p.codigo))];
        return json({ produtos, fonte: daComunidade.length > 0 ? "comunidade" : r.fonte });
      } catch (e) {
        if (daComunidade.length > 0) return json({ produtos: daComunidade, fonte: "comunidade" });
        console.error("falha em produtos", e instanceof Error ? e.message : "erro desconhecido");
        await anotarErro(deps, "fonte_indisponivel", e, "busca de produtos");
        return json({ erro: "fonte_indisponivel", mensagem: "O banco de produtos não respondeu agora. Tente de novo em instantes." }, 502);
      }
    }
    try {
      const codigo = codigoValido(url.searchParams.get("codigo"));
      const salvo = com && codigo ? await semFalhar(() => com.produto(codigo), null) : null;
      // Lido por foto do rótulo: só existe aqui. Do Open Food Facts: o caminho normal confere de novo a cada 30 dias.
      if (salvo && salvo.origem === "Foto do rótulo") {
        if (com) await semFalhar(() => com.salvarProduto(salvo), undefined);
        return json({ produto: salvo, fonte: "comunidade" });
      }
      let r;
      try {
        r = await buscarPorCodigo(env.USO, url.searchParams.get("codigo") ?? "", deps.buscadorProdutos);
      } catch (e) {
        if (salvo) return json({ produto: salvo, fonte: "comunidade" });
        throw e;
      }
      if (r.produto && com) {
        const p = r.produto;
        await semFalhar(() => com.salvarProduto({ ...p, codigo: p.codigo ?? codigo }), undefined);
      }
      return r.produto ? json(r) : json({ erro: "nao_encontrado", nome: r.nome ?? null }, 404);
    } catch (e) {
      console.error("falha em produtos", e instanceof Error ? e.message : "erro desconhecido");
      await anotarErro(deps, "fonte_indisponivel", e, "código de barras");
      return json({ erro: "fonte_indisponivel", mensagem: "O banco de produtos não respondeu agora. Tente de novo em instantes." }, 502);
    }
  }

  // Relatório de erro enviado pelo app (só quando a pessoa toca em "Enviar relatório").
  if (req.method === "POST" && url.pathname === "/v1/erros") {
    if (!comprovante(req)) return json({ erro: "sem_assinatura" }, 402);
    let corpo: unknown;
    try {
      corpo = await req.json();
    } catch {
      return json({ erro: "corpo_invalido" }, 400);
    }
    const r = limparRelatorio(corpo);
    if (!r) return json({ erro: "corpo_invalido" }, 400);
    if (deps.erros) await semFalhar(() => deps.erros!.registrar(r), undefined);
    return json({ ok: true });
  }

  // Correções de peso das fotos, anônimas: alimento, peso que a foto disse e peso salvo. Uma vez por dia por usuário.
  if (req.method === "POST" && url.pathname === "/v1/correcoes") {
    const tk = comprovante(req);
    const ass = tk ? await deps.consultarAssinatura(tk) : null;
    if (!tk || !ass?.temAcesso) return json({ erro: "sem_assinatura" }, 402);
    let corpo: { itens?: unknown };
    try {
      corpo = await req.json();
    } catch {
      return json({ erro: "corpo_invalido" }, 400);
    }
    const itens = limparCorrecoes(corpo.itens);
    const com = deps.comunidade;
    if (!com) return json({ ok: true, aceitos: 0 });
    const usuario = await idDoComprovante(tk);
    const aceito = await semFalhar(() => com.registrarCorrecoes(usuario, hojeBrasil(), itens), false);
    return json({ ok: true, aceitos: aceito ? itens.length : 0 });
  }

  const ehRotulo = url.pathname === "/v1/rotulo";
  if (req.method !== "POST" || (url.pathname !== "/v1/analisar" && !(ehRotulo && deps.lerRotulo))) {
    return json({ erro: "nao_encontrado" }, 404);
  }

  const token = comprovante(req);
  const assinatura = token ? await deps.consultarAssinatura(token) : null;
  if (!token || !assinatura?.temAcesso) {
    return json(
      { erro: "sem_assinatura", estado: assinatura?.estado ?? "sem_assinatura", mensagem: "Assine para analisar fotos." },
      402,
    );
  }

  let corpo: { imagem_base64?: unknown; tipo?: unknown; descricao?: unknown };
  try {
    corpo = await req.json();
  } catch {
    return json({ erro: "corpo_invalido" }, 400);
  }
  const imagem = corpo.imagem_base64;
  const tipo = corpo.tipo as TipoImagem;
  if (typeof imagem !== "string" || imagem.length === 0 || !TIPOS.includes(tipo)) {
    return json({ erro: "corpo_invalido", mensagem: "Envie imagem_base64 e tipo (jpeg, png ou webp)." }, 400);
  }
  if (imagem.length > TAMANHO_MAXIMO_BASE64) return json({ erro: "imagem_grande" }, 413);

  const usuario = await idDoComprovante(token);
  const limite = Number(env.LIMITE_DIARIO) || 100;
  const restantes = await consumirFoto(env.USO, usuario, limite);
  if (restantes === null) {
    return json({ erro: "limite_diario", mensagem: "Muitas fotos analisadas hoje. Por segurança, a análise volta amanhã." }, 429);
  }

  try {
    if (ehRotulo) {
      const rotulo = await deps.lerRotulo!(imagem, tipo);
      if (!rotulo.tem_tabela) await devolverFoto(env.USO, usuario);
      // Rótulo de um produto que não estava cadastrado: fica para o próximo que escanear o mesmo código.
      const codigo = codigoValido(url.searchParams.get("codigo"));
      const com = deps.comunidade;
      if (rotulo.tem_tabela && codigo && rotulo.nome && com) {
        await semFalhar(
          () =>
            com.salvarProduto({
              nome: rotulo.nome, marca: rotulo.marca, codigo, kcal: rotulo.kcal_100g, proteinaG: rotulo.proteina_100g,
              carboidratoG: rotulo.carboidrato_100g, gorduraG: rotulo.gordura_100g, fibraG: rotulo.fibra_100g,
              sodioMg: rotulo.sodio_mg_100g, porcaoG: rotulo.porcao_g || null, origem: "Foto do rótulo",
              liquido: /\b(leite|suco|bebida|refrigerante|agua|água|iogurte liquido|ml)\b/i.test(rotulo.nome),
            }),
          undefined,
        );
      }
      return json({ ...rotulo, fotos_restantes_hoje: rotulo.tem_tabela ? restantes : restantes + 1 });
    }
    // Texto opcional da pessoa dizendo o que é o prato (para analisar de novo); só letras e pontuação simples, até 120 caracteres.
    const descricao = typeof corpo.descricao === "string" ? corpo.descricao.replace(/[^\p{L}\p{N} ,.;:()%/+-]/gu, " ").replace(/\s+/g, " ").trim().slice(0, 120) : "";
    const resultado = await deps.analisarFoto(imagem, tipo, descricao || undefined);
    // Ajuste coletivo: alimentos que muita gente corrige (ex.: a foto costuma exagerar a banana).
    const com = deps.comunidade;
    if (com) {
      const ids = resultado.itens.map((i) => i.taco_id).filter((i): i is number => i != null);
      const fatores = await semFalhar(() => com.fatores(ids), new Map<number, number>());
      resultado.itens = aplicarFatores(resultado.itens, fatores);
    }
    return json({ ...resultado, fotos_restantes_hoje: restantes });
  } catch (e) {
    await devolverFoto(env.USO, usuario);
    if (e instanceof ErroAnalise) return json({ erro: e.codigo, mensagem: e.message }, 422);
    console.error("falha na análise", e instanceof Error ? e.message : "erro desconhecido");
    await anotarErro(deps, "falha_analise", e, ehRotulo ? "foto do rótulo" : "foto do prato");
    return json({ erro: "falha_temporaria", mensagem: "Não conseguimos analisar agora. Tente de novo." }, 502);
  }
}

/** Consulta o Google Play com cache no KV, para não perguntar a cada foto. */
export function consultaComCache(env: Env, buscar: (token: string) => Promise<Assinatura>) {
  return async (token: string): Promise<Assinatura> => {
    const chave = `ass:${await idDoComprovante(token)}`;
    const guardada = await env.USO.get(chave);
    if (guardada) return JSON.parse(guardada) as Assinatura;
    const nova = await buscar(token);
    await env.USO.put(chave, JSON.stringify(nova), { expirationTtl: CACHE_ASSINATURA_S });
    return nova;
  };
}

export default {
  async fetch(req: Request, envOriginal: Env): Promise<Response> {
    // Com o banco D1 criado, contador de fotos e memórias passam a ficar nele (limite gratuito 100× maior que o do KV).
    const env: Env = envOriginal.BANCO ? { ...envOriginal, USO: cacheD1(envOriginal.BANCO) as unknown as KVNamespace } : envOriginal;
    const cliente = new Anthropic({ apiKey: env.ANTHROPIC_API_KEY });
    const chaveTeste = env.CHAVE_TESTE && env.CHAVE_TESTE.length > 10 ? env.CHAVE_TESTE : null;
    return tratar(req, env, {
      consultarAssinatura: consultaComCache(env, async (token) => {
        if (chaveTeste && token === chaveTeste) {
          return { estado: "ativa", temAcesso: true, expiraEm: null, plano: "teste" };
        }
        const ficha = lerFichaDeCodigo(token);
        if (ficha) {
          return env.BANCO ? verificarCodigo(env.BANCO, ficha.codigo, ficha.aparelho) : { estado: "sem_assinatura", temAcesso: false, expiraEm: null, plano: null };
        }
        const conta = JSON.parse(env.PLAY_CONTA_SERVICO) as ContaServico;
        const compra = await buscarCompra(env.PLAY_PACOTE, token, conta);
        return interpretar(compra ?? {});
      }),
      analisarFoto: (imagem, tipo, descricao) => analisarFoto(cliente, imagem, tipo, descricao),
      lerRotulo: (imagem, tipo) => lerRotulo(cliente, imagem, tipo),
      comunidade: env.BANCO ? comunidadeD1(env.BANCO) : undefined,
      resgatarCodigo: envOriginal.BANCO ? (c, a) => resgatarCodigo(envOriginal.BANCO!, c, a) : undefined,
      erros: env.BANCO
        ? errosD1(env.BANCO, { chaveResend: env.RESEND_CHAVE, destino: env.ALERTA_EMAIL ?? "contato.pratocerto@gmail.com" })
        : undefined,
    });
  },
};
