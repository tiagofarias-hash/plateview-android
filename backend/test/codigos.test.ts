import { describe, expect, it } from "vitest";
import { tratar, type Env, type Dependencias } from "../src/index";
import { aparelhoValido, lerFichaDeCodigo, normalizarCodigo, resgatarCodigo, verificarCodigo } from "../src/codigos";

type Linha = { dias: number; aparelho: string | null; expira: number | null; cancelado: number };
function bancoFalso(linhas: Record<string, Linha>) {
  return {
    prepare(sql: string) {
      let a: unknown[] = [];
      const q = {
        bind: (...x: unknown[]) => { a = x; return q; },
        run: async () => {
          if (sql.startsWith("UPDATE codigos SET aparelho")) {
            const l = linhas[a[2] as string];
            if (l && l.aparelho === null) { l.aparelho = a[0] as string; l.expira = a[1] as number | null; }
          }
        },
        first: async () => linhas[a[0] as string] ?? null,
      };
      return q;
    },
  } as unknown as D1Database;
}
const AP1 = "aparelho-um-1234567890";
const AP2 = "aparelho-dois-123456789";
const novo = (dias = 30): Linha => ({ dias, aparelho: null, expira: null, cancelado: 0 });

describe("códigos de acesso", () => {
  it("normaliza o texto digitado", () => {
    expect(normalizarCodigo("teste-abcd-efgh")).toBe("TESTEABCDEFGH");
    expect(normalizarCodigo("ab")).toBeNull();
    expect(normalizarCodigo(5)).toBeNull();
    expect(aparelhoValido("curto")).toBeNull();
    expect(lerFichaDeCodigo(`codigo:TESTEABCDEFGH:${AP1}`)).toEqual({ codigo: "TESTEABCDEFGH", aparelho: AP1 });
    expect(lerFichaDeCodigo("outro-token")).toBeNull();
  });

  it("primeiro uso prende ao aparelho e conta a validade; outro aparelho é recusado", async () => {
    const db = bancoFalso({ TESTEAAAA: novo(30) });
    const agora = 1_700_000_000_000;
    const r = await resgatarCodigo(db, "TESTEAAAA", AP1, agora);
    expect(r).toMatchObject({ ok: true, assinatura: { temAcesso: true, plano: "codigo" } });
    expect(await resgatarCodigo(db, "TESTEAAAA", AP1, agora + 1000)).toMatchObject({ ok: true });
    expect(await resgatarCodigo(db, "TESTEAAAA", AP2, agora)).toEqual({ ok: false, motivo: "em_uso" });
    expect((await verificarCodigo(db, "TESTEAAAA", AP2, agora)).temAcesso).toBe(false);
    expect((await verificarCodigo(db, "TESTEAAAA", AP1, agora + 29 * 86400_000)).temAcesso).toBe(true);
    expect((await verificarCodigo(db, "TESTEAAAA", AP1, agora + 31 * 86400_000)).temAcesso).toBe(false);
    expect(await resgatarCodigo(db, "TESTEAAAA", AP1, agora + 31 * 86400_000)).toEqual({ ok: false, motivo: "expirado" });
  });

  it("vitalício não vence; cancelado e inexistente são recusados", async () => {
    const db = bancoFalso({ VITA: novo(0), CANC: { ...novo(30), cancelado: 1 } });
    await resgatarCodigo(db, "VITA", AP1);
    const v = await verificarCodigo(db, "VITA", AP1, Date.now() + 5000 * 86400_000);
    expect(v).toMatchObject({ temAcesso: true, expiraEm: null });
    expect(await resgatarCodigo(db, "CANC", AP1)).toEqual({ ok: false, motivo: "cancelado" });
    expect(await resgatarCodigo(db, "NADA", AP1)).toEqual({ ok: false, motivo: "invalido" });
  });

  it("POST /v1/codigo responde com o comprovante do código", async () => {
    const env = { LIMITE_DIARIO: "2" } as unknown as Env;
    const deps: Dependencias = {
      consultarAssinatura: async () => ({ estado: "sem_assinatura", temAcesso: false, expiraEm: null, plano: null }),
      analisarFoto: async () => ({ eh_comida: true, itens: [], observacao: "" }),
      resgatarCodigo: (c, a) => resgatarCodigo(bancoFalso({ TESTEXYZXYZXY: novo(30) }), c, a),
    };
    const pedido = (codigo: string) =>
      new Request("https://api/v1/codigo", { method: "POST", body: JSON.stringify({ codigo, aparelho: AP1 }), headers: { "content-type": "application/json" } });
    const ok = await tratar(pedido("teste-xyzx-yzxy"), env, deps);
    expect(ok.status).toBe(200);
    expect(await ok.json()).toMatchObject({ temAcesso: true, comprovante: `codigo:TESTEXYZXYZXY:${AP1}` });
    const ruim = await tratar(pedido("errado-1234"), env, deps);
    expect(ruim.status).toBe(403);
    expect((await tratar(pedido("x"), env, deps)).status).toBe(400);
  });
});
