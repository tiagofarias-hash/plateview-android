import dados from "../../data/taco.json";

export interface Alimento {
  id: number;
  nome: string;
  categoria: string;
  kcal: number | null;
  proteina_g: number | null;
  carboidrato_g: number | null;
  gordura_g: number | null;
  fibra_g: number | null;
  sodio_mg: number | null;
}

export const ALIMENTOS: Alimento[] = (dados as { alimentos: Alimento[] }).alimentos;

const porId = new Map(ALIMENTOS.map((a) => [a.id, a]));

export function buscarPorId(id: number): Alimento | undefined {
  return porId.get(id);
}

/** Lista "id|nome" usada no prompt. Ordem fixa para o cache do prompt funcionar. */
export const LISTA_TACO = ALIMENTOS.map((a) => `${a.id}|${a.nome}`).join("\n");
