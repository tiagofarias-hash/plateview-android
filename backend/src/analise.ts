import Anthropic from "@anthropic-ai/sdk";
import { zodOutputFormat } from "@anthropic-ai/sdk/helpers/zod";
import { z } from "zod";
import { LISTA_TACO, buscarPorId } from "./taco";
import { IDS_EXTRAS, LISTA_EXTRAS } from "./extras";
import { IDS_REDES } from "./redes";
import { casarRede } from "./casarRedes";

export const MODELO = "claude-haiku-5-5";

const ItemSchema = z.object({
  taco_id: z.number().int().nullable(),
  nome: z.string(),
  base: z.string(),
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
- em base, antes de dar o peso, diga em poucas palavras como mediu (ex.: "1 banana prata pequena, sem casca", "2 escumadeiras de arroz");
- estime em gramas só a parte comestível (sem casca, osso ou caroço).

Como estimar o peso (siga esta ordem):
1. Alimentos que vêm em unidade (frutas, ovos, pães, salgados, bifes, fatias): conte as unidades, classifique o tamanho e use os pesos abaixo. Não estime pelo volume.
2. Alimentos servidos no prato (arroz, feijão, massa, purê, salada): compare com o prato (raso de 24 a 27 cm), talheres (garfo de 19 cm, colher de sopa) e mão.
3. Sem nenhuma referência de tamanho na foto (fruta sozinha na mesa, close), use o tamanho PEQUENO a MÉDIO, nunca o grande, e marque a confiança como "media". A foto de perto faz tudo parecer maior.

Pesos de referência da parte comestível (pequeno / médio / grande):
- Banana prata: 40 / 55 / 70 g. Banana nanica: 60 / 80 / 100 g. Banana maçã: 35 / 50 / 65 g. Banana da terra: 90 / 130 / 180 g.
- Maçã: 100 / 130 / 170 g. Laranja (gomos): 100 / 130 / 170 g. Pera: 110 / 140 / 180 g. Mamão papaia (metade): 140 / 180 / 220 g. Manga: 150 / 220 / 300 g. Tangerina: 70 / 100 / 130 g. Kiwi: 60 / 75 / 90 g. Morango (unidade): 12 g. Uva (unidade): 5 g.
- Ovo de galinha: 45 / 50 / 60 g. Pão francês: 50 g. Fatia de pão de forma: 25 g. Pão de queijo: 20 / 40 / 70 g. Fatia de queijo: 20 g. Fatia de presunto: 15 g. Coxinha, pastel ou kibe de lanchonete: 80 a 120 g.
- Bife: 80 / 110 / 150 g. Filé de frango: 90 / 120 / 160 g. Coxa de frango (sem osso): 50 a 70 g. Sobrecoxa (sem osso): 70 a 90 g. Linguiça (gomo): 60 a 80 g.
- Arroz: colher de sopa cheia 25 g, escumadeira cheia 90 g. Feijão: concha média 90 g. Macarrão: pegador 110 g. Purê: colher de servir 80 g. Salada de folhas: um punhado 20 g.
- marque a confiança: "alta" se o alimento e a porção estão claros, "media" se um dos dois é incerto, "baixa" se ambos são incertos.

Conte cada alimento uma vez só. Molhos e óleo só entram se forem visíveis.
Se a foto não for de comida, devolva eh_comida = false e itens vazio.
Em observacao, escreva uma frase curta em português para o usuário, por exemplo uma dica para a próxima foto ou o que foi difícil de estimar.

Lanches de redes de fast-food (McDonald's, Burger King, KFC, Bob's, Habib's, Giraffas): se a embalagem, a bandeja ou o produto mostrar a rede, escreva em nome o item como no cardápio oficial seguido da rede (ex.: "Big Mac (McDonald's)", "Whopper (Burger King)", "Balde de frango KFC"), use taco_id null e estime o peso do que está na foto. O app casa esse nome com a tabela oficial da rede.

Se a pessoa disser o que é o prato, confie nisso: ela sabe melhor que a foto. Use o que ela escreveu para escolher o alimento e o nome.

Tabela TACO (id|nome):
${LISTA_TACO}

Alimentos extras, para pratos e doces que a TACO não tem (id|nome). Prefira um extra quando ele descrever melhor o que está no prato (ex.: "Pastel de maçã com canela"):
${LISTA_EXTRAS}`;

export type TipoImagem = "image/jpeg" | "image/png" | "image/webp";

export async function analisarFoto(cliente: Anthropic, imagemBase64: string, tipo: TipoImagem, descricao?: string): Promise<Resposta> {
  const resposta = await cliente.messages.parse({
    model: MODELO,
    max_tokens: 4000,
    system: [{ type: "text", text: INSTRUCOES, cache_control: { type: "ephemeral" } }],
    output_config: { effort: "medium", format: zodOutputFormat(RespostaSchema) },
    messages: [
      {
        role: "user",
        content: [
          { type: "image", source: { type: "base64", media_type: tipo, data: imagemBase64 } },
          {
            type: "text",
            text: descricao
              ? `A pessoa informou que isto é: "${descricao}". Quais alimentos e quantos gramas tem nesta refeição?`
              : "Quais alimentos e quantos gramas tem nesta refeição?",
          },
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
      .map((i) => {
        const valido = i.taco_id != null && (buscarPorId(i.taco_id) || IDS_EXTRAS.has(i.taco_id) || IDS_REDES.has(i.taco_id));
        const gramas = Math.min(Math.round(i.gramas), 2000);
        // Item de rede reconhecido pelo nome: usa o cardápio oficial e, se o peso estimado está perto, o peso oficial do item.
        const rede = casarRede(i.nome);
        if (rede) {
          const perto = Math.abs(gramas - rede.porcao) <= rede.porcao * 0.4;
          return { ...i, taco_id: rede.id, gramas: perto ? Math.round(rede.porcao) : gramas };
        }
        return { ...i, taco_id: valido ? i.taco_id : null, gramas };
      }),
  };
}

export class ErroAnalise extends Error {
  constructor(public codigo: string, mensagem: string) {
    super(mensagem);
  }
}
