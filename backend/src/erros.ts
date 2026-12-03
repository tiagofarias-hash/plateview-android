// Registro de erros (do servidor e do app) no D1, com aviso por e-mail.
// Nada de dados pessoais: só tipo do erro, tela, versão e modelo do aparelho.

export interface RelatorioErro {
  /** "servidor" ou "app". */
  origem: string;
  /** Tipo curto, ex.: "fonte_indisponivel", "falha_analise", "queda_app". */
  tipo: string;
  mensagem: string;
  tela?: string;
  versao?: string;
  aparelho?: string;
}

export interface RegistroErros {
  registrar(r: RelatorioErro): Promise<void>;
}

const MAX_POR_DIA = 300;
const INTERVALO_AVISO_MS = 60 * 60 * 1000;
const GUARDAR_DIAS = 30;

const TABELA =
  "CREATE TABLE IF NOT EXISTS erros (hash TEXT PRIMARY KEY, origem TEXT NOT NULL, tipo TEXT NOT NULL, mensagem TEXT NOT NULL, tela TEXT, versao TEXT, aparelho TEXT, vezes INTEGER NOT NULL, primeira INTEGER NOT NULL, ultima INTEGER NOT NULL, avisado INTEGER NOT NULL)";
let pronto = false;

function cortar(s: unknown, max: number): string {
  return typeof s === "string" ? s.replace(/\s+/g, " ").trim().slice(0, max) : "";
}

/** Limpa o relatório vindo do app (limita tamanho, ignora campos que não existem). */
export function limparRelatorio(bruto: unknown, origem = "app"): RelatorioErro | null {
  if (!bruto || typeof bruto !== "object") return null;
  const b = bruto as Record<string, unknown>;
  const tipo = cortar(b.tipo, 60);
  const mensagem = cortar(b.mensagem, 400);
  if (!tipo || !mensagem) return null;
  return { origem, tipo, mensagem, tela: cortar(b.tela, 60), versao: cortar(b.versao, 30), aparelho: cortar(b.aparelho, 60) };
}

async function hashDe(r: RelatorioErro): Promise<string> {
  // Números e códigos longos saem da conta, para o mesmo erro cair sempre no mesmo grupo.
  const base = `${r.origem}|${r.tipo}|${r.tela ?? ""}|${r.mensagem.replace(/\d+/g, "#")}`;
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(base));
  return [...new Uint8Array(bytes)].slice(0, 12).map((b) => b.toString(16).padStart(2, "0")).join("");
}

export interface OpcoesAviso {
  /** Chave do Resend (segredo). Sem ela, só registra. */
  chaveResend?: string;
  destino?: string;
  enviar?: (assunto: string, texto: string) => Promise<void>;
}

export function enviarPeloResend(chave: string, destino: string): (assunto: string, texto: string) => Promise<void> {
  return async (assunto, texto) => {
    const r = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: { authorization: `Bearer ${chave}`, "content-type": "application/json" },
      body: JSON.stringify({ from: "PratoCerto Alertas <onboarding@resend.dev>", to: [destino], subject: assunto, text: texto }),
    });
    if (!r.ok) throw new Error(`resend ${r.status}`);
  };
}

export function errosD1(db: D1Database, aviso: OpcoesAviso = {}, agora: () => number = Date.now): RegistroErros {
  const enviar = aviso.enviar ?? (aviso.chaveResend && aviso.destino ? enviarPeloResend(aviso.chaveResend, aviso.destino) : null);
  return {
    async registrar(r) {
      if (!pronto) {
        await db.prepare(TABELA).run();
        pronto = true;
      }
      const t = agora();
      const hash = await hashDe(r);
      const existente = await db.prepare("SELECT vezes, avisado FROM erros WHERE hash = ?").bind(hash).first<{ vezes: number; avisado: number }>();
      if (!existente) {
        // Trava: no máximo MAX_POR_DIA erros novos por dia, para ninguém encher o banco.
        const hoje = await db.prepare("SELECT COUNT(*) AS n FROM erros WHERE primeira > ?").bind(t - 24 * 3600 * 1000).first<{ n: number }>();
        if ((hoje?.n ?? 0) >= MAX_POR_DIA) return;
        await db
          .prepare("INSERT INTO erros (hash, origem, tipo, mensagem, tela, versao, aparelho, vezes, primeira, ultima, avisado) VALUES (?,?,?,?,?,?,?,?,?,?,?)")
          .bind(hash, r.origem, r.tipo, r.mensagem, r.tela ?? null, r.versao ?? null, r.aparelho ?? null, 1, t, t, 0)
          .run();
      } else {
        await db.prepare("UPDATE erros SET vezes = vezes + 1, ultima = ? WHERE hash = ?").bind(t, hash).run();
      }
      const ultimoAviso = existente?.avisado ?? 0;
      if (enviar && t - ultimoAviso >= INTERVALO_AVISO_MS) {
        await db.prepare("UPDATE erros SET avisado = ? WHERE hash = ?").bind(t, hash).run();
        const vezes = (existente?.vezes ?? 0) + 1;
        const assunto = `[PratoCerto] ${r.origem === "app" ? "Erro no app" : "Erro no servidor"}: ${r.tipo}`;
        const texto = [
          r.mensagem,
          "",
          `Origem: ${r.origem}`,
          r.tela ? `Tela: ${r.tela}` : "",
          r.versao ? `Versão do app: ${r.versao}` : "",
          r.aparelho ? `Aparelho: ${r.aparelho}` : "",
          `Vezes que aconteceu: ${vezes}`,
          "",
          "Para eu analisar, abra a conversa do PratoCerto e escreva: analisar erros.",
        ].filter((l, i, a) => l !== "" || a[i - 1] !== "").join("\n");
        try {
          await enviar(assunto, texto);
        } catch (e) {
          console.error("falha ao enviar alerta", e instanceof Error ? e.message : "erro desconhecido");
        }
      }
      // De vez em quando apaga o que é velho.
      if (Math.random() < 0.02) await db.prepare("DELETE FROM erros WHERE ultima < ?").bind(t - GUARDAR_DIAS * 24 * 3600 * 1000).run();
    },
  };
}
