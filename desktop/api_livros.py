"""Busca de metadados de livros em várias bases públicas (nenhuma exige chave).

Fontes de dados (consultadas em paralelo e mescladas campo a campo):
    openlibrary    Open Library, dados da edição
    olbusca        Open Library Busca, dados da obra (gêneros, capa, ano)
    googlebooks    Google Books
    brasilapi      BrasilAPI: CBL e Mercado Editorial, ótima para edições brasileiras
Para ISBNs brasileiros (978-85 e 978-65) a BrasilAPI tem prioridade.

Busca de capa (etapa separada, só quando as fontes de dados não trazem capa;
para na primeira que encontrar):
    capa_ol_isbn       capa da Open Library pelo ISBN
    capa_google_titulo busca no Google Books por "título autor", primeiro resultado com capa
    capa_ol_titulo     busca na Open Library por título e autor

A chave opcional do Google Books (variável GOOGLE_BOOKS_API_KEY) evita o limite
diário compartilhado do acesso anônimo.
"""

import os

from concurrent.futures import ThreadPoolExecutor

import requests

TIMEOUT = 8
# ordem de prioridade padrão; a BrasilAPI sobe para o topo em ISBNs brasileiros
FONTES = ("openlibrary", "olbusca", "googlebooks", "brasilapi")
FONTES_CAPA = ("capa_ol_isbn", "capa_google_titulo", "capa_ol_titulo")
CAMPOS = ("titulo", "autor", "editora", "ano", "paginas", "capa_url", "sinopse")
HEADERS = {"User-Agent": "EstanteISBN/1.1"}


def _get(url, params=None):
    resp = requests.get(url, params=params, timeout=TIMEOUT, headers=HEADERS)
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


def _params_google(**extra):
    chave = os.environ.get("GOOGLE_BOOKS_API_KEY")
    return {**extra, **({"key": chave} if chave else {})}


def _capa_google(volume_info):
    capa = (volume_info.get("imageLinks") or {}).get("thumbnail")
    return capa.replace("http://", "https://") if capa else None


def _googlebooks(isbn):
    d = _get("https://www.googleapis.com/books/v1/volumes", _params_google(q=f"isbn:{isbn}"))
    itens = (d or {}).get("items") or []
    if not itens:
        return None
    v = itens[0].get("volumeInfo", {})
    return {
        "titulo": v.get("title"),
        "autor": ", ".join(v.get("authors", [])[:3]) or None,
        "editora": v.get("publisher"),
        "ano": _ano(v.get("publishedDate")),
        "paginas": v.get("pageCount"),
        "generos": v.get("categories") or [],
        "capa_url": _capa_google(v),
        "sinopse": _limpo(v.get("description")),
    }


_FUNCOES = {
    "brasilapi": _brasilapi,
    "openlibrary": _openlibrary,
    "olbusca": _olbusca,
    "googlebooks": _googlebooks,
}


# ---------- busca de capa ----------

def _capa_ol_isbn(isbn, titulo, autor):
    url = f"https://covers.openlibrary.org/b/isbn/{isbn}-M.jpg"
    resp = requests.head(url + "?default=false", timeout=TIMEOUT, headers=HEADERS, allow_redirects=False)
    return url if resp.status_code in (200, 302) else None


def termo_busca_capa(titulo, autor):
    """Texto usado na busca por título: o título sem subtítulo, mais o primeiro autor."""
    principal = (titulo or "").split(":")[0].strip()
    autor = (autor or "").split(",")[0].strip()
    if autor == "Autor desconhecido":
        autor = ""
    return f"{principal} {autor}".strip()


def _capa_google_titulo(isbn, titulo, autor):
    termo = termo_busca_capa(titulo, autor)
    if not termo:
        return None
    d = _get("https://www.googleapis.com/books/v1/volumes",
             _params_google(q=termo, maxResults=10, printType="books"))
    for item in (d or {}).get("items") or []:
        capa = _capa_google(item.get("volumeInfo", {}))
        if capa:
            return capa
    return None


def _capa_ol_titulo(isbn, titulo, autor):
    principal = (titulo or "").split(":")[0].strip()
    if not principal:
        return None
    params = {"title": principal, "fields": "cover_i", "limit": 10}
    autor = (autor or "").split(",")[0].strip()
    if autor and autor != "Autor desconhecido":
        params["author"] = autor
    d = _get("https://openlibrary.org/search.json", params)
    for doc in (d or {}).get("docs") or []:
        if doc.get("cover_i"):
            return f"https://covers.openlibrary.org/b/id/{doc['cover_i']}-M.jpg"
    return None


_FUNCOES_CAPA = {
    "capa_ol_isbn": _capa_ol_isbn,
    "capa_google_titulo": _capa_google_titulo,
    "capa_ol_titulo": _capa_ol_titulo,
}


def buscar_capa(isbn, titulo, autor, fontes=FONTES_CAPA):
    """Procura uma capa nas fontes de capa, em ordem; devolve a URL ou None."""
    for nome in FONTES_CAPA:
        if nome not in fontes:
            continue
        try:
            url = _FUNCOES_CAPA[nome](isbn, titulo, autor)
        except (requests.RequestException, ValueError, KeyError, TypeError):
            url = None
        if url:
            return url
    return None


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


def buscar_livro(isbn, fontes=FONTES, fontes_capa=FONTES_CAPA):
    """Consulta as fontes em paralelo e devolve o livro mesclado, ou None.

    Se nenhuma fonte de dados trouxer capa, roda a busca de capa separada.
    """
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
    if not livro["capa_url"]:
        livro["capa_url"] = buscar_capa(isbn, livro["titulo"], livro["autor"], fontes_capa)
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
