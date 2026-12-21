"""Leitor de ISBN pela webcam.

Aponte o código de barras do livro para a câmera. Depois de algumas leituras
iguais o ISBN é confirmado, os dados são buscados (primeiro no banco local,
depois na Open Library / Google Books) e o livro é salvo em biblioteca.db.

Teclas: q = sair | 1 = quero ler | 2 = lendo | 3 = lido (para o último livro)
"""

import argparse
import os
import threading

import cv2
from pyzbar import pyzbar
from pyzbar.pyzbar import ZBarSymbol

from api_livros import baixar_capa, buscar_livro
from banco import Biblioteca
from isbn import isbn13_valido

PASTA = os.path.dirname(os.path.abspath(__file__))
PASTA_CAPAS = os.path.join(PASTA, "capas")
LEITURAS_PARA_CONFIRMAR = 10
TECLAS_STATUS = {ord("1"): "QUERO_LER", ord("2"): "LENDO", ord("3"): "LIDO"}
ROTULO_STATUS = {"QUERO_LER": "Quero ler", "LENDO": "Lendo", "LIDO": "Lido"}


class Scanner:
    def __init__(self, caminho_banco, status_padrao):
        self.caminho_banco = caminho_banco
        self.status_padrao = status_padrao
        self.leituras = {}
        self.ultimo_isbn = None
        self.info = None
        self.capa = None
        self.mensagem = None
        self.buscando = False
        os.makedirs(PASTA_CAPAS, exist_ok=True)

    # ---------- busca (em segundo plano para não travar a câmera) ----------

    def _carregar_capa(self, isbn, url):
        caminho = os.path.join(PASTA_CAPAS, f"{isbn}.jpg")
        if not os.path.exists(caminho) and url:
            baixar_capa(url, caminho)
        img = cv2.imread(caminho) if os.path.exists(caminho) else None
        return cv2.resize(img, (120, 180)) if img is not None else None

    def _buscar(self, isbn):
        # sqlite3 exige uma conexão por thread
        with Biblioteca(self.caminho_banco) as bib:
            livro = bib.obter(isbn)
            if livro:
                self.mensagem = "Já está na biblioteca"
            else:
                livro = buscar_livro(isbn)
                if livro:
                    bib.adicionar(livro, self.status_padrao)
                    livro = bib.obter(isbn)
                    self.mensagem = "Adicionado à biblioteca"
                else:
                    self.mensagem = f"ISBN {isbn} não encontrado"
        self.info = livro
        self.capa = self._carregar_capa(isbn, livro.get("capa_url")) if livro else None
        self.buscando = False

    def mudar_status(self, status):
        if not self.info:
            return
        with Biblioteca(self.caminho_banco) as bib:
            bib.definir_status(self.info["isbn"], status)
            self.info = bib.obter(self.info["isbn"])
        self.mensagem = f"Status: {ROTULO_STATUS[status]}"

    # ---------- vídeo ----------

    def processar_frame(self, frame):
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        codigos = pyzbar.decode(gray, symbols=[ZBarSymbol.EAN13])

        if not codigos:
            self.leituras.clear()

        for codigo in codigos:
            isbn = codigo.data.decode("utf-8")
            if not isbn13_valido(isbn):
                continue

            self.leituras[isbn] = self.leituras.get(isbn, 0) + 1
            x, y, w, h = codigo.rect

            if self.leituras[isbn] >= LEITURAS_PARA_CONFIRMAR:
                cv2.rectangle(frame, (x, y), (x + w, y + h), (0, 255, 0), 3)
                cv2.putText(frame, f"ISBN OK: {isbn}", (x, y - 10),
                            cv2.FONT_HERSHEY_SIMPLEX, 0.7, (0, 255, 0), 2)

                if isbn != self.ultimo_isbn and not self.buscando:
                    self.ultimo_isbn = isbn
                    self.buscando = True
                    self.mensagem = "Buscando..."
                    threading.Thread(target=self._buscar, args=(isbn,), daemon=True).start()
            else:
                cv2.rectangle(frame, (x, y), (x + w, y + h), (0, 255, 255), 1)
                cv2.putText(frame, "Validando...", (x, y - 10),
                            cv2.FONT_HERSHEY_SIMPLEX, 0.5, (0, 255, 255), 1)

        self.desenhar_overlay(frame)
        return frame

    def desenhar_overlay(self, frame):
        x, y = 10, 10
        if self.capa is not None:
            h, w, _ = self.capa.shape
            frame[y:y + h, x:x + w] = self.capa
            x += w + 10

        linhas = []
        if self.info:
            linhas.append((self.info["titulo"][:40], 0.6, 2))
            linhas.append((f"Autor: {self.info['autor'][:40]}", 0.5, 1))
            if self.info["generos"]:
                linhas.append((f"Genero: {self.info['generos'][0][:40]}", 0.5, 1))
            linhas.append((f"Status: {ROTULO_STATUS[self.info['status']]}  (1/2/3 altera)", 0.5, 1))
        if self.mensagem:
            linhas.append((self.mensagem, 0.5, 1))

        for i, (texto, escala, espessura) in enumerate(linhas):
            # contorno escuro para legibilidade sobre qualquer fundo
            pos = (x, y + 25 + i * 25)
            cv2.putText(frame, texto, pos, cv2.FONT_HERSHEY_SIMPLEX, escala, (0, 0, 0), espessura + 2)
            cv2.putText(frame, texto, pos, cv2.FONT_HERSHEY_SIMPLEX, escala, (255, 255, 255), espessura)


def iniciar(caminho_banco, camera, status_padrao):
    scanner = Scanner(caminho_banco, status_padrao)
    cam = cv2.VideoCapture(camera)
    cam.set(cv2.CAP_PROP_FRAME_WIDTH, 1280)
    cam.set(cv2.CAP_PROP_FRAME_HEIGHT, 720)

    while True:
        ok, frame = cam.read()
        if not ok:
            break

        cv2.imshow("Leitor de ISBN", scanner.processar_frame(frame))

        tecla = cv2.waitKey(1) & 0xFF
        if tecla == ord("q"):
            break
        if tecla in TECLAS_STATUS:
            scanner.mudar_status(TECLAS_STATUS[tecla])

    cam.release()
    cv2.destroyAllWindows()


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--banco", default=os.path.join(PASTA, "biblioteca.db"), help="arquivo SQLite")
    p.add_argument("--camera", type=int, default=0, help="índice da câmera (padrão 0)")
    p.add_argument("--status", default="LIDO", choices=["QUERO_LER", "LENDO", "LIDO"],
                   help="status dado aos livros novos (padrão LIDO)")
    a = p.parse_args()
    iniciar(a.banco, a.camera, a.status)
