"""Gera Redes.kt (app) e backend/src/redes.ts (servidor) a partir de data/redes/*.json (tabelas oficiais das redes).
Rode de novo sempre que mudar algum JSON:  python3 backend/scripts/gerar_redes.py"""
import json, glob, re, pathlib, zlib, collections
raiz = pathlib.Path(__file__).resolve().parents[2]
MIN = {"de", "da", "do", "das", "dos", "e", "com", "sem", "a", "o", "em", "para", "c/", "ao", "no", "na", "ou"}
SIGLAS = {"blt", "bbq", "kfc", "bk", "xl", "xxl", "m&m", "m&m’s", "gb"}

def limpar(n: str) -> str:
    n = re.sub(r"[®™*]", "", n).strip().rstrip(":").strip()
    n = re.sub(r"\s+", " ", n)
    return n

def titulo(n: str) -> str:
    palavras = n.split(" ")
    mistas = sum(1 for p in palavras if p[:1].islower())
    # só reescreve nomes TODOS EM MAIÚSCULAS ou com "De/Com/E" capitalizados no meio
    todo_maiusculo = n.upper() == n
    out = []
    for i, p in enumerate(palavras):
        b = p.lower()
        if re.fullmatch(r"\d+(ml|g)", b):
            out.append(b)
        elif b in SIGLAS:
            out.append(p.upper() if b != "m&m’s" else "M&M’s")
        elif i > 0 and b in MIN:
            out.append(b)
        elif todo_maiusculo or (p[:1].isupper() and p[1:].islower()):
            out.append(b[:1].upper() + b[1:])
        else:
            out.append(p)
    return " ".join(out)

def nome_limpo(n: str) -> str:
    n = titulo(limpar(n))
    n = re.sub(r"(\d+)\s*[mM][lL]\b", r"\1 ml", n)
    n = n.replace("Pç ", "").replace("’S", "’s")
    return n

itens = []
for arq in sorted(glob.glob(str(raiz / "data/redes/*.json"))):
    d = json.load(open(arq, encoding="utf-8"))
    for x in d["itens"]:
        nome = nome_limpo(x["nome"])
        valores = {k: x.get(k) for k in ("kcal", "prot_g", "carb_g", "gord_g", "fibra_g", "sodio_mg")}
        valores = {k: (v if v is not None else 0.0) for k, v in valores.items()}
        por = x.get("porcao")
        un = x.get("unidade")
        m = re.search(r"(\d+)\s*ml", nome, re.I)
        if m:  # o tamanho está no nome (ex.: "Coca-Cola 500 ml"); as bebidas do McDonald's já vêm por copo
            novo = float(m.group(1))
            if por and abs(por - novo) > 1:
                f = novo / por
                valores = {k: v * f for k, v in valores.items()}
            por, un = novo, "ml"
        elif por is None:
            por, un = 100.0, "unidade"  # tabela por unidade, sem peso: 100 g do app = 1 unidade
        liquido = un == "ml"
        f = 100.0 / por
        itens.append(dict(rede=x["rede"], cat=x.get("categoria") or "Cardápio", nome=nome, por=por, un=un, liquido=liquido,
                          kcal=valores["kcal"] * f, prot=valores["prot_g"] * f, carb=valores["carb_g"] * f,
                          gord=valores["gord_g"] * f, fibra=valores["fibra_g"] * f, sodio=valores["sodio_mg"] * f))

# nomes repetidos na mesma rede: acrescenta a porção
grupos = collections.defaultdict(list)
for it in itens:
    grupos[(it["rede"], it["nome"])].append(it)
final = []
for (rede, nome), lst in grupos.items():
    vistos = []
    for it in lst:
        ch = (round(it["kcal"], 1), round(it["por"], 1))
        if ch in [(round(v["kcal"], 1), round(v["por"], 1)) for v in vistos]:
            continue
        vistos.append(it)
    for it in vistos:
        sufixo = ""
        if len(vistos) > 1 and not re.search(r"\d+ ?(g|ml)\b", nome):
            sufixo = f" – {it['por']:g} {'ml' if it['liquido'] else 'g'}"
        it["nome_final"] = f"{nome}{sufixo}"
        final.append(it)

# ids estáveis (a partir do nome), entre 20000 e 89999, sem bater com a TACO, os extras nem os alimentos do usuário
usados = set()
for it in sorted(final, key=lambda i: (i["rede"], i["nome_final"])):
    base = 20000 + zlib.crc32(f"{it['rede']}|{it['nome_final']}".encode()) % 70000
    while base in usados:
        base += 1
    usados.add(base)
    it["id"] = base
final.sort(key=lambda i: (i["rede"], i["cat"], i["nome_final"]))

def lin(it):
    nm = f"{it['nome_final']} ({it['rede']})"
    r = lambda v: f"{v:.1f}".rstrip("0").rstrip(".")
    return "|".join([str(it["id"]), it["rede"], it["cat"], nm, r(it["por"]), "1" if it["liquido"] else "0",
                     r(it["kcal"]), r(it["prot"]), r(it["carb"]), r(it["gord"]), r(it["fibra"]), r(it["sodio"]), it["un"]])
linhas = [lin(i) for i in final]

# Kotlin: constantes de texto em pedaços (limite de 64 KB por constante)
pedacos, atual, tam = [], [], 0
for l in linhas:
    b = len(l.encode()) + 1
    if tam + b > 30000:
        pedacos.append(atual); atual, tam = [], 0
    atual.append(l); tam += b
pedacos.append(atual)
kt = ['package br.com.plateview.app.dados', '',
      '// GERADO por backend/scripts/gerar_redes.py a partir de data/redes/*.json (tabelas oficiais das redes). Não edite à mão.',
      '// Linha: id|rede|categoria|nome|porção padrão|líquido(1/0)|kcal|prot|carb|gord|fibra|sódio (valores por 100 g ou 100 ml)|unidade', '',
      '/** Cardápios de redes de fast-food e lanchonetes, com os valores oficiais de cada rede. */', 'object Redes {']
for i, p in enumerate(pedacos):
    corpo = "\\n".join(l.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") for l in p)
    kt.append(f'    private const val D{i} = "{corpo}"')
kt += ['', '    val nomes: List<String> = listOf(' + ", ".join('"' + n.replace('"', '\\"') + '"' for n in sorted({i["rede"] for i in final})) + ')', '',
       '    val todos: List<Alimento> by lazy {',
       '        listOf(' + ", ".join(f"D{i}" for i in range(len(pedacos))) + ').flatMap { it.split("\\n") }.filter { it.isNotBlank() }.map { l ->',
       '            val c = l.split("|")',
       '            Alimento(',
       '                id = c[0].toInt(), nome = c[3], categoria = "Redes · " + c[1], kcal = c[6].toDouble(), proteina_g = c[7].toDouble(),',
       '                carboidrato_g = c[8].toDouble(), gordura_g = c[9].toDouble(), fibra_g = c[10].toDouble(), sodio_mg = c[11].toDouble(),',
       '                liquido = c[5] == "1", porcaoPadraoG = c[4].toDouble(), rede = c[1],',
       '            )', '        }', '    }', '}', '']
(raiz / "android/app/src/main/java/br/com/plateview/app/dados/Redes.kt").write_text("\n".join(kt), encoding="utf-8")

ts = f'''// GERADO por backend/scripts/gerar_redes.py a partir de data/redes/*.json. Não edite à mão.
// Cardápios de redes (id|rede|nome|porção em g ou ml). O app tem os valores; o servidor casa o nome que a foto reconheceu.

export const LISTA_REDES = {json.dumps(chr(10).join("|".join([str(i["id"]), i["rede"], f"{i['nome_final']} ({i['rede']})", f"{i['por']:g}"]) for i in final), ensure_ascii=False)};

export const IDS_REDES = new Set<number>(LISTA_REDES.split("\\n").map((l) => Number(l.split("|")[0])));
'''
(raiz / "backend/src/redes.ts").write_text(ts, encoding="utf-8")
print(len(final), "itens;", len(pedacos), "pedaços;", len(set(i["rede"] for i in final)), "redes")
