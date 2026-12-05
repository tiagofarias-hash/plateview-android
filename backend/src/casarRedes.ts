import { LISTA_REDES } from "./redes";

// Quando a foto mostra um lanche de rede (embalagem, bandeja, balde), o modelo escreve o nome com a rede.
// Aqui esse nome vira o item do cardápio oficial da rede (id e peso do item), sem gastar mais texto no prompt.

interface ItemRede {
  id: number;
  rede: string;
  tokens: string[];
  porcao: number;
}

function normalizar(s: string): string {
  return s
    .toLowerCase()
    .normalize("NFD")
    .replace(/\p{M}+/gu, "")
    .replace(/[^a-z0-9 ]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

// palavra (já normalizada) que identifica a rede -> nome da rede no cardápio
const CHAVES: Array<[RegExp, string]> = [
  [/\b(mc ?donald s?|mcdonald s?|macdonald s?|mc ?donalds|mcdonalds)\b/, "McDonald's"],
  [/\b(burger king|bk)\b/, "Burger King"],
  [/\b(kfc|kentucky)\b/, "KFC"],
  [/\b(bob s|bobs)\b/, "Bob's"],
  [/\b(habib s|habibs|habib)\b/, "Habib's"],
  [/\b(giraffas|giraffa)\b/, "Giraffas"],
];

let itens: ItemRede[] | null = null;
function carregar(): ItemRede[] {
  if (itens) return itens;
  itens = LISTA_REDES.split("\n").map((l) => {
    const [id, rede, nome, por] = l.split("|");
    const semRede = nome.replace(/\s*\([^()]*\)\s*$/, "");
    return { id: Number(id), rede, tokens: normalizar(semRede).split(" ").filter(Boolean), porcao: Number(por) };
  });
  return itens;
}

export function redeCitada(nome: string): string | null {
  const n = normalizar(nome);
  for (const [rx, rede] of CHAVES) if (rx.test(n)) return rede;
  return null;
}

/** Acha o item do cardápio da rede que melhor combina com o nome. Devolve null se não houver combinação boa. */
export function casarRede(nome: string): { id: number; porcao: number } | null {
  const rede = redeCitada(nome);
  if (!rede) return null;
  let n = normalizar(nome);
  for (const [rx] of CHAVES) n = n.replace(new RegExp(rx.source, "g"), " ");
  const alvo = n.split(" ").filter((t) => t && t !== "do" && t !== "da" && t !== "de" && t !== "s");
  if (alvo.length === 0) return null;
  let melhor: { id: number; porcao: number; nota: number } | null = null;
  for (const it of carregar()) {
    if (it.rede !== rede) continue;
    const comuns = alvo.filter((t) => it.tokens.includes(t)).length;
    if (comuns === 0) continue;
    const nota = (2 * comuns) / (alvo.length + it.tokens.length);
    if (!melhor || nota > melhor.nota) melhor = { id: it.id, porcao: it.porcao, nota };
  }
  return melhor && melhor.nota >= 0.6 ? { id: melhor.id, porcao: melhor.porcao } : null;
}
