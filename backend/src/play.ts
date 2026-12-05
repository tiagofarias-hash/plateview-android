import { SignJWT, importPKCS8 } from "jose";

/**
 * Consulta de assinaturas no Google Play (Android Publisher API, subscriptionsv2).
 * Precisa de uma conta de serviço do Google Cloud com acesso ao app no Play Console.
 */

export type EstadoAssinatura =
  | "teste" // dentro dos 7 dias grátis
  | "ativa"
  | "cancelada" // renovação desligada, mas ainda dentro do período pago
  | "problema_pagamento" // cobrança falhou; Google dá um prazo e o acesso continua
  | "suspensa" // cobrança falhou e o prazo acabou (on hold): sem acesso até corrigir
  | "pausada"
  | "pendente" // ex.: boleto ainda não compensado
  | "expirada"
  | "sem_assinatura";

export interface Assinatura {
  estado: EstadoAssinatura;
  temAcesso: boolean;
  /** Fim do período atual (ISO), quando existir. */
  expiraEm: string | null;
  plano: string | null;
}

export const OFERTA_TESTE = "teste-7-dias";

const ACESSO: Record<EstadoAssinatura, boolean> = {
  teste: true,
  ativa: true,
  cancelada: true,
  problema_pagamento: true,
  suspensa: false,
  pausada: false,
  pendente: false,
  expirada: false,
  sem_assinatura: false,
};

interface LineItem {
  productId?: string;
  expiryTime?: string;
  autoRenewingPlan?: { autoRenewEnabled?: boolean };
  offerDetails?: { basePlanId?: string; offerId?: string };
}

export interface CompraPlay {
  subscriptionState?: string;
  startTime?: string;
  lineItems?: LineItem[];
}

/** Traduz a resposta do Google Play para os estados do app. Função pura, testada. */
export function interpretar(compra: CompraPlay, agora: Date = new Date()): Assinatura {
  const item = compra.lineItems?.[0];
  const expira = item?.expiryTime ?? null;
  const vencida = expira != null && new Date(expira) <= agora;
  const plano = item?.offerDetails?.basePlanId ?? null;
  const emTeste =
    item?.offerDetails?.offerId === OFERTA_TESTE &&
    compra.startTime != null &&
    agora.getTime() - new Date(compra.startTime).getTime() < 7 * 24 * 3600 * 1000;

  let estado: EstadoAssinatura;
  switch (compra.subscriptionState) {
    case "SUBSCRIPTION_STATE_ACTIVE":
      estado = vencida ? "expirada" : item?.autoRenewingPlan?.autoRenewEnabled === false ? "cancelada" : emTeste ? "teste" : "ativa";
      break;
    case "SUBSCRIPTION_STATE_CANCELED":
      estado = vencida || expira == null ? "expirada" : "cancelada";
      break;
    case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD":
      estado = "problema_pagamento";
      break;
    case "SUBSCRIPTION_STATE_ON_HOLD":
      estado = "suspensa";
      break;
    case "SUBSCRIPTION_STATE_PAUSED":
      estado = "pausada";
      break;
    case "SUBSCRIPTION_STATE_PENDING":
      estado = "pendente";
      break;
    case "SUBSCRIPTION_STATE_EXPIRED":
      estado = "expirada";
      break;
    default:
      estado = "sem_assinatura";
  }
  return { estado, temAcesso: ACESSO[estado], expiraEm: expira, plano };
}

export interface ContaServico {
  client_email: string;
  private_key: string;
}

let tokenCache: { valor: string; validoAte: number } | null = null;

async function tokenAcesso(conta: ContaServico, buscar: typeof fetch): Promise<string> {
  if (tokenCache && Date.now() < tokenCache.validoAte) return tokenCache.valor;
  const chave = await importPKCS8(conta.private_key, "RS256");
  const agora = Math.floor(Date.now() / 1000);
  const jwt = await new SignJWT({ scope: "https://www.googleapis.com/auth/androidpublisher" })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(conta.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(agora)
    .setExpirationTime(agora + 3600)
    .sign(chave);
  const r = await buscar("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: jwt }),
  });
  if (!r.ok) throw new Error(`Google OAuth ${r.status}`);
  const j = (await r.json()) as { access_token: string; expires_in: number };
  tokenCache = { valor: j.access_token, validoAte: Date.now() + (j.expires_in - 300) * 1000 };
  return j.access_token;
}

/** Busca a compra no Google Play. Devolve null se o token não existe (404/410). */
export async function buscarCompra(
  pacote: string,
  purchaseToken: string,
  conta: ContaServico,
  buscar: typeof fetch = fetch,
): Promise<CompraPlay | null> {
  const token = await tokenAcesso(conta, buscar);
  const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(pacote)}/purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`;
  const r = await buscar(url, { headers: { authorization: `Bearer ${token}` } });
  if (r.status === 404 || r.status === 410 || r.status === 400) return null;
  if (!r.ok) throw new Error(`Google Play ${r.status}`);
  return (await r.json()) as CompraPlay;
}
