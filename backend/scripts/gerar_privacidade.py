#!/usr/bin/env python3
"""Gera backend/src/privacidade.ts a partir de docs/politica-de-privacidade.md (página pública /privacidade)."""
import html, json, re, pathlib

raiz = pathlib.Path(__file__).resolve().parents[2]
md = (raiz / "docs/politica-de-privacidade.md").read_text(encoding="utf-8").splitlines()

def inline(t):
    t = html.escape(t, quote=False)
    t = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", t)
    return re.sub(r"([\w.+-]+@[\w-]+\.[\w.]+?)(?=[.,]?(\s|$|<))", r'<a href="mailto:\1">\1</a>', t)

titulo, subtitulo, corpo, lista = "", "", [], False
for l in md:
    if l.startswith("- "):
        if not lista: corpo.append("<ul>"); lista = True
        corpo.append("<li>" + inline(l[2:]) + "</li>"); continue
    if lista: corpo.append("</ul>"); lista = False
    if not l.strip(): continue
    if l.startswith("## "): corpo.append("<h2>" + inline(l[3:]) + "</h2>")
    elif l.startswith("# "): titulo = html.escape(l[2:], quote=False)
    elif l.startswith("Última atualização") and not subtitulo: subtitulo = html.escape(l, quote=False)
    else: corpo.append("<p>" + inline(l) + "</p>")
if lista: corpo.append("</ul>")

LOGO = (
    '<img class="logo" alt="PlateView" src="data:image/png;base64,'
    + (pathlib.Path(__file__).with_name("logo_b64.txt").read_text().strip())
    + '">'
)
CSS = (
    ":root{--verde:#0D5933;--escuro:#044323;--suave:#E6F6EC;--manga:#FF7A2F}"
    "*{box-sizing:border-box}body{margin:0;font-family:system-ui,-apple-system,'Segoe UI',Roboto,sans-serif;line-height:1.65;color:#1b2a22;background:#f6fbf8}"
    "header{background:linear-gradient(135deg,#0D5933,#044323);color:#fff;padding:28px 16px}"
    ".topo{max-width:760px;margin:0 auto;display:flex;align-items:center;gap:16px}"
    ".logo{width:64px;height:64px;flex:none;border-radius:16px;box-shadow:0 4px 14px rgba(0,0,0,.2)}"
    "header h1{margin:0;font-size:1.5rem;line-height:1.2}header p{margin:4px 0 0;opacity:.9;font-size:.95rem}"
    "main{max-width:760px;margin:0 auto;padding:24px 16px 48px}"
    "h2{font-size:1.2rem;color:var(--escuro);margin:2em 0 .5em;padding-left:12px;border-left:4px solid var(--manga)}"
    "ul{padding-left:1.2em}li{margin:.4em 0}a{color:var(--verde)}"
    "footer{text-align:center;color:#5b6b62;font-size:.85rem;padding:0 16px 32px}"
    "@media (prefers-color-scheme:dark){body{background:#0f1a14;color:#e3efe8}h2{color:#9BE15D}a{color:#9BE15D}footer{color:#9fb3a7}}"
)
pagina = (
    '<!doctype html><html lang="pt-BR"><head><meta charset="utf-8">'
    '<meta name="viewport" content="width=device-width,initial-scale=1">'
    f"<title>{titulo}</title><style>{CSS}</style></head><body>"
    f'<header><div class="topo">{LOGO}<div><h1>{titulo}</h1><p>{subtitulo}</p></div></div></header>'
    "<main>" + "\n".join(corpo) + "</main>"
    "<footer>PlateView · sem anúncios · seu diário fica no seu celular</footer></body></html>"
)
saida = raiz / "backend/src/privacidade.ts"
saida.write_text(
    "// Gerado por backend/scripts/gerar_privacidade.py a partir de docs/politica-de-privacidade.md.\n"
    "// Para mudar o texto, edite o .md e rode: python3 backend/scripts/gerar_privacidade.py\n"
    "export const PAGINA_PRIVACIDADE = " + json.dumps(pagina, ensure_ascii=False) + ";\n",
    encoding="utf-8",
)
print("ok", len(pagina), "bytes")
