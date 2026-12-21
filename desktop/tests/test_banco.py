import json
import sqlite3
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from banco import Biblioteca  # noqa: E402
from isbn import isbn13_valido, normalizar  # noqa: E402

try:
    from api_livros import mesclar, ordem_das_fontes, termo_busca_capa
except ImportError:  # requests não instalado
    mesclar = None

EXEMPLO = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                       "exemplos", "barcodes.json")


class TestIsbn(unittest.TestCase):
    def test_isbn13(self):
        self.assertTrue(isbn13_valido("9788533608818"))
        self.assertFalse(isbn13_valido("9788533608817"))  # dígito errado
        self.assertFalse(isbn13_valido("7891234567895"))  # EAN de produto, não livro

    def test_normalizar(self):
        self.assertEqual(normalizar("978-85-336-0881-8"), "9788533608818")
        self.assertEqual(normalizar("0-306-40615-2"), "9780306406157")
        self.assertIsNone(normalizar("123"))


@unittest.skipIf(mesclar is None, "requests não instalado")
class TestMescla(unittest.TestCase):
    def test_prioridade_e_generos(self):
        a = {"titulo": "1984", "autor": None, "generos": ["Literatura", "literatura"]}
        b = {"titulo": "Nineteen", "autor": "George Orwell", "paginas": 416, "generos": ["Distopia"]}
        m = mesclar([a, b])
        self.assertEqual((m["titulo"], m["autor"], m["paginas"]), ("1984", "George Orwell", 416))
        self.assertEqual(m["generos"], ["Literatura", "Distopia"])

    def test_brasilapi_primeiro_para_isbn_brasileiro(self):
        self.assertEqual(ordem_das_fontes("9788535914849")[0], "brasilapi")
        self.assertEqual(ordem_das_fontes("9780306406157")[0], "openlibrary")


    def test_termo_busca_capa(self):
        self.assertEqual(termo_busca_capa("Box Harry Potter: Edição Ilustrada", "J.K. Rowling"),
                         "Box Harry Potter J.K. Rowling")
        self.assertEqual(termo_busca_capa("1984", "George Orwell, Outro"), "1984 George Orwell")
        self.assertEqual(termo_busca_capa("1984", "Autor desconhecido"), "1984")


class TestBiblioteca(unittest.TestCase):
    def setUp(self):
        self.bib = Biblioteca(":memory:")

    def tearDown(self):
        self.bib.fechar()

    def test_adicionar_sem_duplicar(self):
        livro = {"isbn": "9788533608818", "titulo": "O Hobbit", "autor": "Tolkien",
                 "generos": ["fantasia"]}
        self.assertTrue(self.bib.adicionar(livro))
        self.assertFalse(self.bib.adicionar(livro))
        salvo = self.bib.obter("9788533608818")
        self.assertEqual(salvo["generos"], ["fantasia"])
        self.assertEqual(salvo["status"], "LIDO")
        self.assertIsNotNone(salvo["lido_em"])

    def test_status_avaliacao_notas(self):
        self.bib.adicionar({"isbn": "9788533608818", "titulo": "O Hobbit", "autor": "Tolkien"},
                           status="QUERO_LER")
        self.assertIsNone(self.bib.obter("9788533608818")["lido_em"])
        self.bib.definir_status("9788533608818", "LIDO")
        self.bib.avaliar("9788533608818", 5)
        self.bib.anotar("9788533608818", "ótimo")
        l = self.bib.obter("9788533608818")
        self.assertEqual((l["status"], l["avaliacao"], l["notas"]), ("LIDO", 5, "ótimo"))
        self.assertIsNotNone(l["lido_em"])
        with self.assertRaises(ValueError):
            self.bib.avaliar("9788533608818", 6)

    def test_importar_json_antigo_e_exportar(self):
        self.assertEqual(self.bib.importar_json(EXEMPLO), 2)
        self.assertEqual(self.bib.importar_json(EXEMPLO), 0)
        self.assertEqual(len(self.bib.listar(termo="hobbit")), 1)

        with tempfile.TemporaryDirectory() as d:
            saida = os.path.join(d, "export.json")
            self.assertEqual(self.bib.exportar_json(saida), 2)
            with open(saida, encoding="utf-8") as f:
                dados = json.load(f)
            self.assertEqual(dados["versao"], 1)

            outra = Biblioteca(":memory:")
            self.assertEqual(outra.importar_json(saida), 2)
            outra.fechar()

    def test_completar_so_campos_vazios(self):
        self.bib.adicionar({"isbn": "9788533608818", "titulo": "O Hobbit", "autor": "Tolkien",
                            "paginas": 300})
        self.bib.avaliar("9788533608818", 4)
        self.assertTrue(self.bib.completar("9788533608818",
                                           {"paginas": 999, "sinopse": "Bilbo", "generos": ["fantasia"]}))
        l = self.bib.obter("9788533608818")
        self.assertEqual((l["paginas"], l["sinopse"], l["generos"], l["avaliacao"]),
                         (300, "Bilbo", ["fantasia"], 4))

    def test_migra_banco_antigo(self):
        with tempfile.TemporaryDirectory() as d:
            caminho = os.path.join(d, "v1.db")
            con = sqlite3.connect(caminho)
            con.execute("CREATE TABLE livros (isbn TEXT PRIMARY KEY, titulo TEXT NOT NULL, "
                        "autor TEXT NOT NULL, editora TEXT, ano INTEGER, paginas INTEGER, "
                        "generos TEXT NOT NULL DEFAULT '[]', capa_url TEXT, status TEXT NOT NULL "
                        "DEFAULT 'LIDO', avaliacao INTEGER, notas TEXT, adicionado_em TEXT NOT NULL, "
                        "lido_em TEXT)")
            con.commit()
            con.close()
            with Biblioteca(caminho) as bib:
                self.assertTrue(bib.adicionar({"isbn": "9788533608818", "titulo": "O Hobbit",
                                               "autor": "Tolkien", "sinopse": "x"}))
                self.assertEqual(bib.obter("9788533608818")["sinopse"], "x")

    def test_migra_check_de_status_antigo(self):
        # bancos até a v1.4 só aceitavam 3 status no CHECK
        with tempfile.TemporaryDirectory() as d:
            caminho = os.path.join(d, "v14.db")
            con = sqlite3.connect(caminho)
            con.execute("CREATE TABLE livros (isbn TEXT PRIMARY KEY, titulo TEXT NOT NULL, "
                        "autor TEXT NOT NULL, editora TEXT, ano INTEGER, paginas INTEGER, "
                        "generos TEXT NOT NULL DEFAULT '[]', capa_url TEXT, sinopse TEXT, "
                        "status TEXT NOT NULL DEFAULT 'LIDO' CHECK (status IN ('QUERO_LER', 'LENDO', 'LIDO')), "
                        "avaliacao INTEGER, notas TEXT, adicionado_em TEXT NOT NULL, lido_em TEXT)")
            con.execute("INSERT INTO livros (isbn, titulo, autor, status, adicionado_em) "
                        "VALUES ('9788533608818', 'O Hobbit', 'Tolkien', 'LENDO', '2026-01-01')")
            con.commit()
            con.close()
            with Biblioteca(caminho) as bib:
                self.assertEqual(bib.obter("9788533608818")["titulo"], "O Hobbit")
                self.assertTrue(bib.definir_status("9788533608818", "PAUSADO"))
                self.assertTrue(bib.adicionar({"isbn": "9788535914849", "titulo": "Dom Casmurro",
                                               "autor": "Machado"}, status="ABANDONADO"))
                self.assertEqual(bib.estatisticas()["por_status"]["ABANDONADO"], 1)

    def test_estatisticas(self):
        self.bib.importar_json(EXEMPLO)
        e = self.bib.estatisticas()
        self.assertEqual(e["total"], 2)
        self.assertEqual(e["por_status"]["LIDO"], 2)


if __name__ == "__main__":
    unittest.main()
