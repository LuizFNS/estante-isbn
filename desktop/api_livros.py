"""Busca de metadados de livros em várias bases públicas (nenhuma exige chave).

Fontes:
    brasilapi      BrasilAPI: CBL e Mercado Editorial, ótima para edições brasileiras
    openlibrary    Open Library, dados da edição
    olbusca        Open Library Busca, dados da obra (gêneros, capa, ano)
    googlebooks    Google Books
    capaol         Capa da Open Library pelo ISBN (só a capa)

Todas são consultadas em paralelo e o resultado é mesclado: cada campo vem da
primeira fonte (na ordem de prioridade) que o tiver. Para ISBNs brasileiros
(978-85 e 978-65) a BrasilAPI tem prioridade.
"""

from concurrent.futures import ThreadPoolExecutor

import requests

TIMEOUT = 8
# ordem de prioridade padrão; a BrasilAPI sobe para o topo em ISBNs brasileiros
FONTES = ("openlibrary", "olbusca", "googlebooks", "brasilapi", "capaol")
CAMPOS = ("titulo", "autor", "editora", "ano", "paginas", "capa_url", "sinopse")
HEADERS = {"User-Agent": "EstanteISBN/1.1"}


def _get(url):
    resp = requests.get(url, timeout=TIMEOUT, headers=HEADERS)
    if resp.status_code == 404:
        return None
    resp.raise_for_status()
    return resp.json()


def _ano(texto):
    if not texto:
        return None
    for parte in str(texto).replace(",", " ").replace("-", " ").split():
        if len(parte) >= 4 and parte[:4].isdigit():
            return int(parte[:4])
    return None


def _limpo(texto):
    texto = (texto or "").strip()
    return texto or None


def _brasilapi(isbn):
    d = _get(f"https://brasilapi.com.br/api/isbn/v1/{isbn}")
    if not d or not d.get("title"):
        return None
    titulo = d["title"]
    if d.get("subtitle"):
        titulo += f": {d['subtitle']}"
    autores = d.get("authors") or []
    return {
        "titulo": titulo,
        # a lista da CBL mistura autor, tradutor e ilustrador; o primeiro é o autor
        "autor": autores[0] if autores else None,
        "editora": d.get("publisher"),
        "ano": d.get("year"),
        "paginas": d.get("page_count"),
        "generos": d.get("subjects") or [],
        "capa_url": d.get("cover_url"),
        "sinopse": _limpo(d.get("synopsis")),
    }


def _openlibrary(isbn):
    d = _get(f"https://openlibrary.org/api/books?bibkeys=ISBN:{isbn}&format=json&jscmd=data")
    livro = (d or {}).get(f"ISBN:{isbn}")
    if not livro:
        return None
    autores = livro.get("authors", [])
    editoras = livro.get("publishers", [])
    generos = [s.get("name") if isinstance(s, dict) else s for s in livro.get("subjects", [])]
    return {
        "titulo": livro.get("title"),
        "autor": ", ".join(a["name"] for a in autores[:3]) or None,
        "editora": editoras[0]["name"] if editoras else None,
        "ano": _ano(livro.get("publish_date")),
        "paginas": livro.get("number_of_pages"),
        "generos": generos,
        "capa_url": (livro.get("cover") or {}).get("medium"),
        "sinopse": None,
    }


def _olbusca(isbn):
    d = _get(
        f"https://openlibrary.org/search.json?isbn={isbn}"
        "&fields=title,author_name,subject,first_publish_year,number_of_pages_median,cover_i"
    )
    docs = (d or {}).get("docs") or []
    if not docs:
        return None
    o = docs[0]
    return {
        "titulo": o.get("title"),
        "autor": ", ".join((o.get("author_name") or [])[:3]) or None,
        "editora": None,
        "ano": o.get("first_publish_year"),
        "paginas": o.get("number_of_pages_median"),
        "generos": o.get("subject") or [],
        "capa_url": f"https://covers.openlibrary.org/b/id/{o['cover_i']}-M.jpg" if o.get("cover_i") else None,
        "sinopse": None,
    }


def _googlebooks(isbn):
    d = _get(f"https://www.googleapis.com/books/v1/volumes?q=isbn:{isbn}")
    itens = (d or {}).get("items") or []
    if not itens:
        return None
    v = itens[0].get("volumeInfo", {})
    capa = (v.get("imageLinks") or {}).get("thumbnail")
    return {
        "titulo": v.get("title"),
        "autor": ", ".join(v.get("authors", [])[:3]) or None,
        "editora": v.get("publisher"),
        "ano": _ano(v.get("publishedDate")),
        "paginas": v.get("pageCount"),
        "generos": v.get("categories") or [],
        "capa_url": capa.replace("http://", "https://") if capa else None,
        "sinopse": _limpo(v.get("description")),
    }


def _capaol(isbn):
    url = f"https://covers.openlibrary.org/b/isbn/{isbn}-M.jpg?default=false"
    resp = requests.head(url, timeout=TIMEOUT, headers=HEADERS, allow_redirects=False)
    if resp.status_code in (200, 302):
        return {"capa_url": url.replace("?default=false", "")}
    return None


_FUNCOES = {
    "brasilapi": _brasilapi,
    "openlibrary": _openlibrary,
    "olbusca": _olbusca,
    "googlebooks": _googlebooks,
    "capaol": _capaol,
}


def ordem_das_fontes(isbn, fontes=FONTES):
    ordem = list(FONTES)
    if isbn.startswith(("97885", "97865")):
        ordem.remove("brasilapi")
        ordem.insert(0, "brasilapi")
    return [f for f in ordem if f in fontes]


def mesclar(resultados):
    """Mescla resultados já ordenados por prioridade."""
    livro = {c: None for c in CAMPOS}
    generos = []
    for r in resultados:
        for c in CAMPOS:
            if livro[c] is None and r.get(c):
                livro[c] = r[c]
        for g in r.get("generos") or []:
            g = (g or "").strip()
            if g and g.lower() not in (x.lower() for x in generos):
                generos.append(g)
    livro["generos"] = generos[:5]
    return livro


def buscar_livro(isbn, fontes=FONTES):
    """Consulta as fontes em paralelo e devolve o livro mesclado, ou None."""
    ordem = ordem_das_fontes(isbn, fontes)

    def consultar(nome):
        try:
            return _FUNCOES[nome](isbn)
        except (requests.RequestException, ValueError, KeyError, TypeError):
            return None

    with ThreadPoolExecutor(max_workers=len(ordem) or 1) as ex:
        resultados = [r for r in ex.map(consultar, ordem) if r]

    livro = mesclar(resultados)
    if not livro["titulo"]:
        return None
    livro["isbn"] = isbn
    livro["autor"] = livro["autor"] or "Autor desconhecido"
    return livro


def baixar_capa(url, caminho):
    """Baixa a capa para `caminho`. Devolve True se o arquivo existir ao final."""
    try:
        resp = requests.get(url, timeout=TIMEOUT, headers=HEADERS)
        resp.raise_for_status()
    except requests.RequestException:
        return False
    with open(caminho, "wb") as f:
        f.write(resp.content)
    return True
