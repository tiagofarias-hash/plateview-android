import { describe, expect, it } from "vitest";
import { errosD1, limparRelatorio } from "../src/erros";

// D1 falso mínimo, só com o que o registro de erros usa.
function bancoFalso() {
  const linhas = new Map<string, { vezes: number; avisado: number; primeira: number }>();
  return {
    linhas,
    prepare(sql: string) {
      let args: unknown[] = [];
      const q = {
        bind: (...a: unknown[]) => { args = a; return q; },
        run: async () => {
          if (sql.startsWith("INSERT")) linhas.set(args[0] as string, { vezes: 1, avisado: 0, primeira: args[8] as number });
          if (sql.startsWith("UPDATE erros SET vezes")) linhas.get(args[1] as string)!.vezes++;
          if (sql.startsWith("UPDATE erros SET avisado")) linhas.get(args[1] as string)!.avisado = args[0] as number;
        },
        first: async () => {
          if (sql.includes("COUNT")) return { n: linhas.size };
          return linhas.get(args[0] as string) ?? null;
        },
      };
      return q;
    },
  } as unknown as D1Database & { linhas: Map<string, { vezes: number; avisado: number }> };
}

describe("errosD1", () => {
  it("avisa por e-mail no primeiro erro e não repete na mesma hora", async () => {
    const db = bancoFalso();
    const enviados: string[] = [];
    let agora = 10_000_000_000;
    const reg = errosD1(db, { enviar: async (a) => void enviados.push(a) }, () => agora);
    const erro = { origem: "servidor", tipo: "fonte_indisponivel", mensagem: "timeout 8123 ms", tela: "busca" };
    await reg.registrar(erro);
    await reg.registrar({ ...erro, mensagem: "timeout 9001 ms" }); // mesmo erro, números diferentes
    expect(enviados).toHaveLength(1);
    expect(enviados[0]).toContain("fonte_indisponivel");
    expect(db.linhas.size).toBe(1);
    agora += 61 * 60 * 1000;
    await reg.registrar(erro);
    expect(enviados).toHaveLength(2);
  });

  it("falha no envio do e-mail não derruba o registro", async () => {
    const reg = errosD1(bancoFalso(), { enviar: async () => { throw new Error("resend 500"); } });
    await expect(reg.registrar({ origem: "app", tipo: "t", mensagem: "m" })).resolves.toBeUndefined();
  });

  it("limparRelatorio recusa vazio e corta campos", () => {
    expect(limparRelatorio({ tipo: "", mensagem: "x" })).toBeNull();
    expect(limparRelatorio("texto")).toBeNull();
    expect(limparRelatorio({ tipo: "a", mensagem: "b", tela: "t".repeat(200) })?.tela?.length).toBe(60);
  });
});
