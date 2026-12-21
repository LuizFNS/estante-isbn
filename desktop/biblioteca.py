"""Gerencia a biblioteca pelo terminal.

Exemplos:
    python biblioteca.py listar
    python biblioteca.py listar --status LENDO
    python biblioteca.py buscar tolkien
    python biblioteca.py adicionar 9788533608818 --status QUERO_LER
    python biblioteca.py status 9788533608818 LIDO
    python biblioteca.py avaliar 9788533608818 5
    python biblioteca.py notas 9788533608818 "Releitura em 2026"
    python biblioteca.py completar            # busca dados que faltam em todos
    python biblioteca.py remover 9788533608818
    python biblioteca.py stats
    python biblioteca.py exportar minha_biblioteca.json
    python biblioteca.py importar exemplos/barcodes.json
"""

import argparse
import os
import sys

from banco import STATUS, Biblioteca

PASTA = os.path.dirname(os.path.abspath(__file__))
ROTULO = {"QUERO_LER": "Quero ler", "LENDO": "Lendo", "LIDO": "Lido"}


def imprimir(livros):
    if not livros:
        print("Nenhum livro.")
        return
    for l in livros:
        estrelas = "★" * (l["avaliacao"] or 0)
        print(f"{l['isbn']}  [{ROTULO[l['status']]:9}] {l['titulo']} — {l['autor']} {estrelas}")
    print(f"\n{len(livros)} livro(s)")


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--banco", default=os.path.join(PASTA, "biblioteca.db"))
    sub = p.add_subparsers(dest="cmd", required=True)

    s = sub.add_parser("listar")
    s.add_argument("--status", choices=STATUS)
    s = sub.add_parser("buscar")
    s.add_argument("termo")
    s = sub.add_parser("adicionar", help="busca um ISBN na internet e adiciona")
    s.add_argument("isbn")
    s.add_argument("--status", choices=STATUS, default="LIDO")
    s = sub.add_parser("status")
    s.add_argument("isbn")
    s.add_argument("novo", choices=STATUS)
    s = sub.add_parser("avaliar")
    s.add_argument("isbn")
    s.add_argument("nota", type=int, choices=range(1, 6))
    s = sub.add_parser("notas")
    s.add_argument("isbn")
    s.add_argument("texto")
    s = sub.add_parser("completar", help="preenche dados que faltam (sinopse, capa, páginas...)")
    s.add_argument("isbn", nargs="?", help="padrão: todos os livros")
    s = sub.add_parser("remover")
    s.add_argument("isbn")
    sub.add_parser("stats")
    s = sub.add_parser("exportar")
    s.add_argument("arquivo")
    s = sub.add_parser("importar")
    s.add_argument("arquivo")

    a = p.parse_args(argv)

    with Biblioteca(a.banco) as bib:
        if a.cmd == "listar":
            imprimir(bib.listar(status=a.status))
        elif a.cmd == "buscar":
            imprimir(bib.listar(termo=a.termo))
        elif a.cmd == "adicionar":
            from api_livros import buscar_livro
            from isbn import normalizar

            isbn = normalizar(a.isbn)
            if not isbn:
                sys.exit(f"ISBN inválido: {a.isbn}")
            if bib.obter(isbn):
                sys.exit("Esse livro já está na biblioteca.")
            livro = buscar_livro(isbn)
            if not livro:
                sys.exit(f"ISBN {isbn} não encontrado.")
            bib.adicionar(livro, a.status)
            print(f"Adicionado: {livro['titulo']} — {livro['autor']}")
        elif a.cmd == "status":
            print("OK" if bib.definir_status(a.isbn, a.novo) else "ISBN não encontrado")
        elif a.cmd == "avaliar":
            print("OK" if bib.avaliar(a.isbn, a.nota) else "ISBN não encontrado")
        elif a.cmd == "notas":
            print("OK" if bib.anotar(a.isbn, a.texto) else "ISBN não encontrado")
        elif a.cmd == "completar":
            from api_livros import buscar_livro

            alvos = [a.isbn] if a.isbn else [l["isbn"] for l in bib.listar()]
            n = 0
            for isbn in alvos:
                dados = buscar_livro(isbn)
                if dados and bib.completar(isbn, dados):
                    n += 1
                    print(f"Atualizado: {dados['titulo']}")
            print(f"{n} de {len(alvos)} livro(s) atualizado(s)")
        elif a.cmd == "remover":
            print("Removido" if bib.remover(a.isbn) else "ISBN não encontrado")
        elif a.cmd == "stats":
            e = bib.estatisticas()
            print(f"Total: {e['total']}")
            for st, n in e["por_status"].items():
                print(f"  {ROTULO[st]}: {n}")
            print(f"Páginas lidas: {e['paginas_lidas']}")
            if e["top_autores"]:
                print("Autores mais presentes:")
                for autor, n in e["top_autores"]:
                    print(f"  {autor}: {n}")
            if e["top_generos"]:
                print("Gêneros mais presentes:")
                for g, n in e["top_generos"]:
                    print(f"  {g}: {n}")
        elif a.cmd == "exportar":
            print(f"{bib.exportar_json(a.arquivo)} livro(s) exportado(s) para {a.arquivo}")
        elif a.cmd == "importar":
            print(f"{bib.importar_json(a.arquivo)} livro(s) novo(s) importado(s)")


if __name__ == "__main__":
    main()
