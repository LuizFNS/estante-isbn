"""Busca de metadados de livros: Open Library, com Google Books como alternativa."""

import requests

TIMEOUT = 6


def _ano(texto):
    if not texto:
        return None
    for parte in str(texto).replace(",", " ").split():
        if parte[:4].isdigit():
            return int(parte[:4])
    return None


def _open_library(isbn):
    url = (
        "https://openlibrary.org/api/books"
        f"?bibkeys=ISBN:{isbn}&format=json&jscmd=data"
    )
    livro = requests.get(url, timeout=TIMEOUT).json().get(f"ISBN:{isbn}")
    if not livro:
        return None

    autores = livro.get("authors", [])
    editoras = livro.get("publishers", [])
    generos = []
    for s in livro.get("subjects", []):
        nome = s.get("name") if isinstance(s, dict) else s
        if nome and nome not in generos:
            generos.append(nome)

    return {
        "isbn": isbn,
        "titulo": livro.get("title") or "Título não encontrado",
        "autor": ", ".join(a["name"] for a in autores[:3]) or "Autor desconhecido",
        "editora": editoras[0]["name"] if editoras else None,
        "ano": _ano(livro.get("publish_date")),
        "paginas": livro.get("number_of_pages"),
        "generos": generos[:5],
        "capa_url": (livro.get("cover") or {}).get("medium"),
    }


def _google_books(isbn):
    url = f"https://www.googleapis.com/books/v1/volumes?q=isbn:{isbn}"
    itens = requests.get(url, timeout=TIMEOUT).json().get("items") or []
    if not itens:
        return None

    v = itens[0].get("volumeInfo", {})
    capa = (v.get("imageLinks") or {}).get("thumbnail")
    if capa:
        capa = capa.replace("http://", "https://")

    return {
        "isbn": isbn,
        "titulo": v.get("title") or "Título não encontrado",
        "autor": ", ".join(v.get("authors", [])[:3]) or "Autor desconhecido",
        "editora": v.get("publisher"),
        "ano": _ano(v.get("publishedDate")),
        "paginas": v.get("pageCount"),
        "generos": v.get("categories", [])[:5],
        "capa_url": capa,
    }


def buscar_livro(isbn):
    """Consulta as fontes em ordem e completa campos que faltarem.

    Devolve um dicionário com os dados do livro, ou None se nada for encontrado.
    """
    resultado = None
    for fonte in (_open_library, _google_books):
        try:
            dados = fonte(isbn)
        except (requests.RequestException, ValueError):
            dados = None
        if not dados:
            continue
        if resultado is None:
            resultado = dados
        else:
            for chave, valor in dados.items():
                if not resultado.get(chave) and valor:
                    resultado[chave] = valor
        if resultado.get("capa_url") and resultado.get("generos"):
            break
    return resultado


def baixar_capa(url, caminho):
    """Baixa a capa para `caminho`. Devolve True se o arquivo existir ao final."""
    try:
        resp = requests.get(url, timeout=TIMEOUT)
        resp.raise_for_status()
    except requests.RequestException:
        return False
    with open(caminho, "wb") as f:
        f.write(resp.content)
    return True
