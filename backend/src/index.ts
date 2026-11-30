import Anthropic from "@anthropic-ai/sdk";
import { analisarFoto, ErroAnalise, type TipoImagem } from "./analise";
import { usuarioDoToken } from "./auth";
import { consumirFoto, devolverFoto } from "./limite";

export interface Env {
  ANTHROPIC_API_KEY: string;
  GOOGLE_CLIENT_ID: string;
  LIMITE_DIARIO: string;
  USO: KVNamespace;
}

const TIPOS: TipoImagem[] = ["image/jpeg", "image/png", "image/webp"];
// ~5 MB em base64. O app já reduz a foto para ~1024 px antes de enviar.
const TAMANHO_MAXIMO_BASE64 = 7_000_000;

function json(corpo: unknown, status = 200): Response {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { "content-type": "application/json; charset=utf-8" },
  });
}

export interface Dependencias {
  usuarioDoToken: typeof usuarioDoToken;
  analisarFoto: (imagem: string, tipo: TipoImagem) => ReturnType<typeof analisarFoto>;
}

export async function tratar(req: Request, env: Env, deps: Dependencias): Promise<Response> {
  const url = new URL(req.url);
  if (req.method === "GET" && url.pathname === "/v1/saude") return json({ ok: true });
  if (req.method !== "POST" || url.pathname !== "/v1/analisar") return json({ erro: "nao_encontrado" }, 404);

  const usuario = await deps.usuarioDoToken(req.headers.get("authorization"), env.GOOGLE_CLIENT_ID);
  if (!usuario) return json({ erro: "nao_autenticado", mensagem: "Entre com sua conta Google." }, 401);

  let corpo: { imagem_base64?: unknown; tipo?: unknown };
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

  // TODO(assinatura): conferir no Google Play se o usuário está no teste grátis ou com assinatura ativa.
  const limite = Number(env.LIMITE_DIARIO) || 100;
  const restantes = await consumirFoto(env.USO, usuario, limite);
  if (restantes === null) {
    return json({ erro: "limite_diario", mensagem: "Muitas fotos analisadas hoje. Por segurança, a análise volta amanhã." }, 429);
  }

  try {
    const resultado = await deps.analisarFoto(imagem, tipo);
    return json({ ...resultado, fotos_restantes_hoje: restantes });
  } catch (e) {
    await devolverFoto(env.USO, usuario);
    if (e instanceof ErroAnalise) return json({ erro: e.codigo, mensagem: e.message }, 422);
    console.error("falha na análise", e);
    return json({ erro: "falha_temporaria", mensagem: "Não conseguimos analisar agora. Tente de novo." }, 502);
  }
}

export default {
  async fetch(req: Request, env: Env): Promise<Response> {
    const cliente = new Anthropic({ apiKey: env.ANTHROPIC_API_KEY });
    return tratar(req, env, {
      usuarioDoToken,
      analisarFoto: (imagem, tipo) => analisarFoto(cliente, imagem, tipo),
    });
  },
};
