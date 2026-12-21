"""Validação e normalização de ISBN."""

import re


def limpar(codigo: str) -> str:
    """Remove hífens, espaços e qualquer caractere que não seja dígito ou X."""
    return re.sub(r"[^0-9Xx]", "", codigo or "").upper()


def isbn13_valido(isbn: str) -> bool:
    """ISBN-13: 13 dígitos, prefixo 978/979 e dígito verificador correto."""
    if not re.fullmatch(r"\d{13}", isbn or ""):
        return False
    if not isbn.startswith(("978", "979")):
        return False
    soma = sum(int(d) * (1 if i % 2 == 0 else 3) for i, d in enumerate(isbn[:12]))
    return (10 - soma % 10) % 10 == int(isbn[12])


def isbn10_valido(isbn: str) -> bool:
    if not re.fullmatch(r"\d{9}[\dX]", isbn or ""):
        return False
    soma = sum((10 - i) * (10 if c == "X" else int(c)) for i, c in enumerate(isbn))
    return soma % 11 == 0


def isbn10_para_13(isbn10: str) -> str:
    base = "978" + isbn10[:9]
    soma = sum(int(d) * (1 if i % 2 == 0 else 3) for i, d in enumerate(base))
    return base + str((10 - soma % 10) % 10)


def normalizar(codigo: str) -> str | None:
    """Devolve o ISBN-13 correspondente ao código, ou None se for inválido."""
    c = limpar(codigo)
    if isbn13_valido(c):
        return c
    if isbn10_valido(c):
        return isbn10_para_13(c)
    return None
