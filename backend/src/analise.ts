import Anthropic from "@anthropic-ai/sdk";
import { zodOutputFormat } from "@anthropic-ai/sdk/helpers/zod";
import { z } from "zod";
import { LISTA_TACO, buscarPorId } from "./taco";

export const MODELO = "claude-haiku-5-5";

const ItemSchema = z.object({
  taco_id: z.number().int().nullable(),
  nome: z.string(),
  gramas: z.number(),
  confianca: z.enum(["alta", "media", "baixa"]),
});

export const RespostaSchema = z.object({
  eh_comida: z.boolean(),
  itens: z.array(ItemSchema),
  observacao: z.string(),
});

export type ItemAnalisado = z.infer<typeof ItemSchema>;
export type Resposta = z.infer<typeof RespostaSchema>;

const INSTRUCOES = `Você analisa fotos de refeições para um app brasileiro de registro alimentar.

Para cada alimento visível no prato:
- escolha o item mais parecido da tabela TACO abaixo e devolva o id dele em taco_id; se nenhum servir, use null;
- em nome, escreva como uma pessoa chamaria o alimento (ex.: "Arroz branco", "Feijão carioca");
- estime a porção em gramas da parte comestível, usando o tamanho do prato, talheres e as outras comidas como referência;
- marque a confiança: "alta" se o alimento e a porção estão claros, "media" se um dos dois é incerto, "baixa" se ambos são incertos.

Conte cada alimento uma vez só. Molhos e óleo só entram se forem visíveis.
Se a foto não for de comida, devolva eh_comida = false e itens vazio.
Em observacao, escreva uma frase curta em português para o usuário, por exemplo uma dica para a próxima foto ou o que foi difícil de estimar.

Tabela TACO (id|nome):
${LISTA_TACO}`;

export type TipoImagem = "image/jpeg" | "image/png" | "image/webp";

export async function analisarFoto(cliente: Anthropic, imagemBase64: string, tipo: TipoImagem): Promise<Resposta> {
  const resposta = await cliente.messages.parse({
    model: MODELO,
    max_tokens: 4000,
    system: [{ type: "text", text: INSTRUCOES, cache_control: { type: "ephemeral" } }],
    output_config: { effort: "low", format: zodOutputFormat(RespostaSchema) },
    messages: [
      {
        role: "user",
        content: [
          { type: "image", source: { type: "base64", media_type: tipo, data: imagemBase64 } },
          { type: "text", text: "Quais alimentos e quantos gramas tem nesta refeição?" },
        ],
      },
    ],
  });

  if (resposta.stop_reason === "refusal") {
    throw new ErroAnalise("recusada", "Não foi possível analisar esta foto.");
  }
  if (resposta.stop_reason === "max_tokens" || !resposta.parsed_output) {
    throw new ErroAnalise("resposta_invalida", "A análise não terminou. Tente de novo.");
  }
  return limparResposta(resposta.parsed_output);
}

/** Descarta ids que não existem na TACO e porções absurdas. */
export function limparResposta(r: Resposta): Resposta {
  return {
    ...r,
    itens: r.itens
      .filter((i) => i.gramas > 0)
      .map((i) => ({
        ...i,
        taco_id: i.taco_id != null && buscarPorId(i.taco_id) ? i.taco_id : null,
        gramas: Math.min(Math.round(i.gramas), 2000),
      })),
  };
}

export class ErroAnalise extends Error {
  constructor(public codigo: string, mensagem: string) {
    super(mensagem);
  }
}
