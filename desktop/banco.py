"""Banco SQLite da biblioteca (substitui o antigo barcodes.json).

O mesmo formato de exportação JSON é usado pelo app Android, então é
possível levar a biblioteca de um para o outro.
"""

import json
import sqlite3
from datetime import datetime, timezone

STATUS = ("QUERO_LER", "LENDO", "LIDO", "PAUSADO", "ABANDONADO")
ROTULOS = {
    "QUERO_LER": "Quero ler", "LENDO": "Lendo", "LIDO": "Lido",
    "PAUSADO": "Pausado", "ABANDONADO": "Abandonado",
}
VERSAO_EXPORTACAO = 1

ESQUEMA = """
CREATE TABLE IF NOT EXISTS livros (
    isbn          TEXT PRIMARY KEY,
    titulo        TEXT NOT NULL,
    autor         TEXT NOT NULL,
    editora       TEXT,
    ano           INTEGER,
    paginas       INTEGER,
    generos       TEXT NOT NULL DEFAULT '[]',
    capa_url      TEXT,
    sinopse       TEXT,
    status        TEXT NOT NULL DEFAULT 'LIDO'
                  CHECK (status IN ('QUERO_LER', 'LENDO', 'LIDO', 'PAUSADO', 'ABANDONADO')),
    avaliacao     INTEGER CHECK (avaliacao BETWEEN 1 AND 5),
    notas         TEXT,
    adicionado_em TEXT NOT NULL,
    lido_em       TEXT
);
CREATE INDEX IF NOT EXISTS idx_livros_status ON livros(status);
CREATE INDEX IF NOT EXISTS idx_livros_autor  ON livros(autor);
"""

CAMPOS = (
    "isbn", "titulo", "autor", "editora", "ano", "paginas", "generos",
    "capa_url", "sinopse", "status", "avaliacao", "notas", "adicionado_em", "lido_em",
)


def agora():
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


class Biblioteca:
    def __init__(self, caminho="biblioteca.db"):
        self.con = sqlite3.connect(caminho)
        self.con.row_factory = sqlite3.Row
        self.con.executescript(ESQUEMA)
        self._migrar()

    def _migrar(self):
        """Atualiza bancos de versões anteriores.

        - v1.0 não tem a coluna sinopse;
        - até a v1.4 o CHECK de status só aceitava QUERO_LER/LENDO/LIDO. O SQLite
          não altera um CHECK, então a tabela é recriada com o esquema atual.
        """
        colunas = {c[1] for c in self.con.execute("PRAGMA table_info(livros)")}
        if "sinopse" not in colunas:
            self.con.execute("ALTER TABLE livros ADD COLUMN sinopse TEXT")
            self.con.commit()
        sql = self.con.execute(
            "SELECT sql FROM sqlite_master WHERE type = 'table' AND name = 'livros'"
        ).fetchone()[0]
        if "ABANDONADO" not in sql:
            campos = ", ".join(CAMPOS)
            with self.con:
                self.con.execute("ALTER TABLE livros RENAME TO livros_antigo")
                self.con.execute("DROP INDEX IF EXISTS idx_livros_status")
                self.con.execute("DROP INDEX IF EXISTS idx_livros_autor")
                self.con.executescript(ESQUEMA)
                self.con.execute(f"INSERT INTO livros ({campos}) SELECT {campos} FROM livros_antigo")
                self.con.execute("DROP TABLE livros_antigo")

    def fechar(self):
        self.con.close()

    def __enter__(self):
        return self

    def __exit__(self, *_):
        self.fechar()

    # ---------- leitura ----------

    @staticmethod
    def _para_dict(linha):
        if linha is None:
            return None
        d = dict(linha)
        d["generos"] = json.loads(d["generos"] or "[]")
        return d

    def obter(self, isbn):
        linha = self.con.execute("SELECT * FROM livros WHERE isbn = ?", (isbn,)).fetchone()
        return self._para_dict(linha)

    def listar(self, status=None, termo=None):
        sql = "SELECT * FROM livros WHERE 1=1"
        args = []
        if status:
            sql += " AND status = ?"
            args.append(status)
        if termo:
            sql += " AND (titulo LIKE ? OR autor LIKE ? OR isbn LIKE ?)"
            args += [f"%{termo}%"] * 3
        sql += " ORDER BY adicionado_em DESC"
        return [self._para_dict(l) for l in self.con.execute(sql, args)]

    def estatisticas(self):
        c = self.con
        por_status = dict(c.execute("SELECT status, COUNT(*) FROM livros GROUP BY status").fetchall())
        paginas = c.execute(
            "SELECT COALESCE(SUM(paginas), 0) FROM livros WHERE status = 'LIDO'"
        ).fetchone()[0]
        autores = c.execute(
            "SELECT autor, COUNT(*) n FROM livros GROUP BY autor ORDER BY n DESC LIMIT 5"
        ).fetchall()
        generos = {}
        for (g,) in c.execute("SELECT generos FROM livros"):
            for nome in json.loads(g or "[]"):
                generos[nome] = generos.get(nome, 0) + 1
        return {
            "total": sum(por_status.values()),
            "por_status": {s: por_status.get(s, 0) for s in STATUS},
            "paginas_lidas": paginas,
            "top_autores": [(a, n) for a, n in autores],
            "top_generos": sorted(generos.items(), key=lambda x: -x[1])[:5],
        }

    # ---------- escrita ----------

    def adicionar(self, livro, status="LIDO"):
        """Insere um livro. Devolve False se o ISBN já existir."""
        if status not in STATUS:
            raise ValueError(f"status inválido: {status}")
        dados = {
            "isbn": livro["isbn"],
            "titulo": livro.get("titulo") or "Título não encontrado",
            "autor": livro.get("autor") or "Autor desconhecido",
            "editora": livro.get("editora"),
            "ano": livro.get("ano"),
            "paginas": livro.get("paginas"),
            "generos": json.dumps(list(livro.get("generos") or [])[:5], ensure_ascii=False),
            "capa_url": livro.get("capa_url") or livro.get("capa"),
            "sinopse": livro.get("sinopse"),
            "status": livro.get("status") or status,
            "avaliacao": livro.get("avaliacao"),
            "notas": livro.get("notas"),
            "adicionado_em": livro.get("adicionado_em") or agora(),
            "lido_em": livro.get("lido_em"),
        }
        if dados["status"] == "LIDO" and not dados["lido_em"]:
            dados["lido_em"] = dados["adicionado_em"]
        cur = self.con.execute(
            f"INSERT OR IGNORE INTO livros ({', '.join(CAMPOS)}) "
            f"VALUES ({', '.join('?' * len(CAMPOS))})",
            [dados[c] for c in CAMPOS],
        )
        self.con.commit()
        return cur.rowcount == 1

    def definir_status(self, isbn, status):
        if status not in STATUS:
            raise ValueError(f"status inválido: {status}")
        lido_em = agora() if status == "LIDO" else None
        cur = self.con.execute(
            "UPDATE livros SET status = ?, "
            "lido_em = CASE WHEN ? = 'LIDO' THEN COALESCE(lido_em, ?) ELSE NULL END "
            "WHERE isbn = ?",
            (status, status, lido_em, isbn),
        )
        self.con.commit()
        return cur.rowcount == 1

    def avaliar(self, isbn, nota):
        if nota is not None and not 1 <= nota <= 5:
            raise ValueError("a avaliação vai de 1 a 5")
        cur = self.con.execute("UPDATE livros SET avaliacao = ? WHERE isbn = ?", (nota, isbn))
        self.con.commit()
        return cur.rowcount == 1

    def anotar(self, isbn, notas):
        cur = self.con.execute("UPDATE livros SET notas = ? WHERE isbn = ?", (notas, isbn))
        self.con.commit()
        return cur.rowcount == 1

    def completar(self, isbn, dados):
        """Preenche só os campos vazios com `dados` (não toca em status, nota e notas)."""
        atual = self.obter(isbn)
        if not atual:
            return False
        mudou = {}
        for campo in ("editora", "ano", "paginas", "capa_url", "sinopse"):
            if not atual.get(campo) and dados.get(campo):
                mudou[campo] = dados[campo]
        if not atual["generos"] and dados.get("generos"):
            mudou["generos"] = json.dumps(dados["generos"][:5], ensure_ascii=False)
        if atual["autor"] == "Autor desconhecido" and dados.get("autor"):
            mudou["autor"] = dados["autor"]
        if mudou:
            sets = ", ".join(f"{c} = ?" for c in mudou)
            self.con.execute(f"UPDATE livros SET {sets} WHERE isbn = ?", [*mudou.values(), isbn])
            self.con.commit()
        return bool(mudou)

    def remover(self, isbn):
        cur = self.con.execute("DELETE FROM livros WHERE isbn = ?", (isbn,))
        self.con.commit()
        return cur.rowcount == 1

    # ---------- exportação / importação ----------

    def exportar_json(self, caminho):
        dados = {
            "versao": VERSAO_EXPORTACAO,
            "exportado_em": agora(),
            "livros": self.listar(),
        }
        with open(caminho, "w", encoding="utf-8") as f:
            json.dump(dados, f, indent=2, ensure_ascii=False)
        return len(dados["livros"])

    def importar_json(self, caminho):
        """Importa uma exportação (do desktop ou do Android) ou o antigo barcodes.json.

        Livros já existentes são mantidos. Devolve quantos foram adicionados.
        """
        with open(caminho, "r", encoding="utf-8") as f:
            dados = json.load(f)
        livros = dados["livros"] if isinstance(dados, dict) else dados
        return sum(1 for livro in livros if self.adicionar(livro))
