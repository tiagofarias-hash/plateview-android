import Anthropic from "@anthropic-ai/sdk";
import { zodOutputFormat } from "@anthropic-ai/sdk/helpers/zod";
import { z } from "zod";
import { MODELO, ErroAnalise, type TipoImagem } from "./analise";

const Schema = z.object({
  tem_tabela: z.boolean(),
  nome: z.string(),
  marca: z.string(),
  /** Quantidade (g ou ml) a que os valores abaixo se referem: 100 se a tabela tem coluna "100 g", senão o tamanho da porção. */
  base_g: z.number(),
  /** Tamanho da porção indicado na embalagem, em g/ml (0 se não aparecer). */
  porcao_g: z.number(),
  kcal: z.number(),
  proteina_g: z.number(),
  carboidrato_g: z.number(),
  gordura_g: z.number(),
  fibra_g: z.number(),
  sodio_mg: z.number(),
});

export type RespostaBruta = z.infer<typeof Schema>;

export interface Rotulo {
  tem_tabela: boolean;
  nome: string;
  marca: string;
  porcao_g: number;
  kcal_100g: number;
  proteina_100g: number;
  carboidrato_100g: number;
  gordura_100g: number;
  fibra_100g: number;
  sodio_mg_100g: number;
}

const INSTRUCOES = `Você lê fotos de rótulos de alimentos brasileiros ("Informação Nutricional") para um app de registro alimentar.

- Se a foto não mostrar uma tabela nutricional legível, devolva tem_tabela = false e zeros.
- Prefira a coluna "100 g" (ou "100 ml"): nesse caso base_g = 100.
- Se só houver a coluna da porção, use esses valores e base_g = tamanho da porção em g/ml.
- Em porcao_g, o tamanho da porção da embalagem (0 se não aparecer).
- Valores em kcal (não kJ), gramas e miligramas de sódio. Se um nutriente não aparecer, use 0.
- nome e marca: o que estiver visível na embalagem; se não houver, deixe "".
Não invente números: use só o que está escrito.`;

export async function lerRotulo(cliente: Anthropic, imagemBase64: string, tipo: TipoImagem): Promise<Rotulo> {
  const resposta = await cliente.messages.parse({
    model: MODELO,
    max_tokens: 2000,
    system: [{ type: "text", text: INSTRUCOES, cache_control: { type: "ephemeral" } }],
    output_config: { effort: "low", format: zodOutputFormat(Schema) },
    messages: [
      {
        role: "user",
        content: [
          { type: "image", source: { type: "base64", media_type: tipo, data: imagemBase64 } },
          { type: "text", text: "Leia a tabela nutricional desta embalagem." },
        ],
      },
    ],
  });
  if (resposta.stop_reason === "refusal") throw new ErroAnalise("recusada", "Não foi possível ler este rótulo.");
  if (resposta.stop_reason === "max_tokens" || !resposta.parsed_output) {
    throw new ErroAnalise("resposta_invalida", "A leitura não terminou. Tente de novo.");
  }
  return normalizarRotulo(resposta.parsed_output);
}

/** Converte para valores por 100 g e descarta números absurdos. Função pura, testada. */
export function normalizarRotulo(r: RespostaBruta): Rotulo {
  const vazio: Rotulo = {
    tem_tabela: false, nome: r.nome.trim(), marca: r.marca.trim(), porcao_g: 0,
    kcal_100g: 0, proteina_100g: 0, carboidrato_100g: 0, gordura_100g: 0, fibra_100g: 0, sodio_mg_100g: 0,
  };
  if (!r.tem_tabela || !(r.base_g > 0)) return vazio;
  const f = 100 / r.base_g;
  const v = (x: number, max: number) => Math.min(Math.max(Math.round(x * f * 10) / 10, 0), max);
  const kcal = v(r.kcal, 900);
  if (kcal <= 0 && v(r.carboidrato_g, 100) + v(r.proteina_g, 100) + v(r.gordura_g, 100) <= 0) return vazio;
  return {
    ...vazio,
    tem_tabela: true,
    porcao_g: Math.min(Math.max(Math.round(r.porcao_g), 0), 2000),
    kcal_100g: kcal,
    proteina_100g: v(r.proteina_g, 100),
    carboidrato_100g: v(r.carboidrato_g, 100),
    gordura_100g: v(r.gordura_g, 100),
    fibra_100g: v(r.fibra_g, 100),
    sodio_mg_100g: v(r.sodio_mg, 40000),
  };
}
