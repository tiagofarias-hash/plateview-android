"""Gera backend/src/extras.ts a partir de Extras.kt, para a foto também reconhecer esses alimentos.
Rode de novo sempre que mexer em Extras.kt:  python3 backend/scripts/gerar_extras.py"""
import re, json, pathlib
raiz = pathlib.Path(__file__).resolve().parents[2]
kt = (raiz / "android/app/src/main/java/br/com/plateview/app/dados/Extras.kt").read_text(encoding="utf-8")
itens = re.findall(r'^\s*a\((\d{4}),\s*"([^"]+)"', kt, re.M)
linhas = "\n".join(f"{i}|{n}" for i, n in itens)
saida = f'''// GERADO por backend/scripts/gerar_extras.py a partir de Extras.kt. Não edite à mão.
// Alimentos do dia a dia que a TACO não traz; o app tem os valores nutricionais, o servidor só precisa do id e do nome.

export const LISTA_EXTRAS = {json.dumps(linhas, ensure_ascii=False)};

export const IDS_EXTRAS = new Set<number>(LISTA_EXTRAS.split("\\n").map((l) => Number(l.split("|")[0])));
'''
(raiz / "backend/src/extras.ts").write_text(saida, encoding="utf-8")
print(len(itens), "alimentos")
