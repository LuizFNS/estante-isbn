import json
import os
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from banco import Biblioteca  # noqa: E402
from isbn import isbn13_valido, normalizar  # noqa: E402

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

    def test_estatisticas(self):
        self.bib.importar_json(EXEMPLO)
        e = self.bib.estatisticas()
        self.assertEqual(e["total"], 2)
        self.assertEqual(e["por_status"]["LIDO"], 2)


if __name__ == "__main__":
    unittest.main()
