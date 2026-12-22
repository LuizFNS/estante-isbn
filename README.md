# MyGrimoire

> Antes chamado Estante ISBN. O repositório continua `estante-isbn`.

Leia o código de barras de um livro e ele vai para a sua estante: título, autor,
editora, ano, páginas, gêneros e capa são buscados automaticamente pelo ISBN.
Depois você marca o que já leu, o que está lendo e o que quer ler, dá notas,
escreve anotações e acompanha suas estatísticas de leitura.

O projeto tem duas partes que usam o mesmo formato de dados:

| Parte | O que é | Banco |
|---|---|---|
| [`android/`](android/) | App Android (Kotlin + Jetpack Compose) | SQLite via Room |
| [`desktop/`](desktop/) | Scanner pela webcam + gerenciador de linha de comando (Python) | SQLite (`biblioteca.db`) |

A biblioteca pode ser levada de um para o outro com **Exportar/Importar JSON**.

As regras de dados, de layout e de release estão em [ESPECIFICACAO.md](ESPECIFICACAO.md).

---

## App Android

### Instalar

Baixe o `mygrimoire-vX.Y.Z.apk` na [página de releases](../../releases/latest)
e abra no celular (é preciso permitir a instalação de apps de fontes
desconhecidas). Requer Android 8.0 ou superior.

> As releases são assinadas sempre com a mesma chave, então uma versão nova
> instala por cima da anterior sem perder a estante.

### Funcionalidades

- **Escanear**: aponte a câmera para o código de barras do livro. O ISBN só é
  aceito depois de ser lido em 3 quadros seguidos e de passar na verificação do
  dígito verificador, o que evita leituras erradas (e ignora códigos de barras
  de produtos que não são livros). Há lanterna e opção de digitar o ISBN.
- **Escaneamento rápido**: em Ajustes (ou no raio da tela do scanner), escolha
  um status e cada livro encontrado entra direto na estante, sem confirmação.
  Abaixo da câmera fica a lista dos últimos escaneados (5, 10, 20 ou 50, à
  escolha), com opção de mudar o status ou desfazer; os não encontrados podem
  ser preenchidos com um toque. Um livro que já está nessa lista é ignorado em
  silêncio se a câmera o ler de novo (sem aviso de "já está na estante").
- **Adicionar por nome**: busca pelo título (e autor) no Google Books e na
  Open Library. Se nada servir, **cadastrar à mão**, com só o título
  obrigatório; o ISBN é opcional (livros sem ISBN recebem um id interno e
  aparecem como "Sem ISBN").
- **Busca automática em várias bases**: primeiro no banco local; se o livro
  for novo, as fontes ativas são consultadas ao mesmo tempo e os dados se
  completam (cada campo vem da primeira fonte que o tiver). Veja
  [Fontes de consulta](#fontes-de-consulta). Se nenhuma base conhecer o ISBN,
  dá para adicionar com título e autor digitados.
- **Visual Grimório** (v1.9, padrão): noite índigo com dourado (ou pergaminho
  no modo claro), nas cores do ícone. No topo da estante ficam o cartão da
  **próxima leitura coletiva** e a prateleira **Lendo agora**, com a barra de
  progresso de cada livro. O status aparece como uma fitinha de marcador na
  capa. A barra de baixo é flutuante, e o botão dourado ao lado dela abre o
  scanner; segurar oferece "Buscar por nome" e "Cadastrar à mão". A tela do
  livro tem a capa grande sobre um fundo com as cores dela, o status em cinco
  botões e o botão "Compartilhar leitura". Quem preferir as telas antigas liga
  **Ajustes → Aparência → Usar o layout antigo**: tudo volta exatamente como na
  v1.8 (o tema Grimório troca para Cerejeira e volta ao desligar).
- **Progresso da leitura** (v1.9): na tela do livro (visual Grimório), o cartão
  "Progresso" aceita a **página atual** ou o **percentual**. Pela página, o
  percentual é calculado com o total de páginas do livro ("61% · pág. 158 de
  256"); sem o total, guarda só a página. O progresso aparece na prateleira
  Lendo agora (os mais adiantados primeiro) e numa barrinha na capa dos livros
  com status Lendo.
- **Estante**: grade de capas. A tela mostra só o essencial:
  - a **lupa** ao lado de Livros/Pastas abre a busca (título, autor, gênero ou
    ISBN, sem diferenciar acentos), que ocupa a linha toda e empurra o resto
    para baixo; o ✕ fecha e limpa;
  - atalhos para **Todos**, **Lendo**, **Quero ler**, **Lido** e **LC**;
  - o botão **Filtros** abre um painel com ordenação, todos os status e
    gênero; os filtros ativos aparecem como etiquetas que se tiram com um toque;
  - o botão **Adicionar** escaneia, busca por nome ou cadastra à mão;
  - o menu ⋮ tem **Buscar capas que faltam** e os submenus **Organizar
    pastas** (nova pasta, pastas por gênero) e **Backup** (exportar e importar
    JSON).
- **Seleção múltipla** (toque e segure):
  - **Livros** (na estante ou dentro de uma pasta): colocar em pastas, mudar o
    status, tirar da pasta ou remover da estante, todos de uma vez.
  - **Pastas**: excluir várias, renomear, juntar numa pasta só, salvar pastas
    automáticas em Minhas pastas e mudar o status de todos os livros delas.
  - Remover livros ou excluir pastas sempre pede confirmação.
- **Pastas** (aba Pastas da estante):
  - **Minhas pastas**: crie, renomeie e exclua pastas como "Favoritos" ou
    "Emprestados" e coloque os livros que quiser. Um livro pode estar em
    várias pastas; excluir uma pasta não apaga os livros.
  - **Organização automática**: pastas montadas sozinhas por **gênero**,
    **autor**, **editora** ou **década**. Qualquer uma pode ser salva como
    pasta sua. "Criar pastas por gênero" gera as pastas de uma vez usando só o
    1º e o 2º gênero de cada livro (os demais costumam ser classificações
    muito específicas e criariam pastas demais).
  - Na tela do livro, "Adicionar à pasta" sugere pastas com os gêneros e os
    autores dele. Tocar num gênero ou no autor abre os livros relacionados.
- **Detalhes do livro**: sinopse, status (Quero ler / Lendo / Lido / Pausado /
  Abandonado), avaliação
  de 1 a 5 estrelas, anotações, pastas, datas de inclusão e de leitura, remoção.
  O lápis abre a **edição das informações** (título, autor, editora, ano,
  páginas, gêneros, endereço da capa e sinopse). No menu ⋮, "Completar dados
  pelas fontes" consulta as bases de novo e preenche o que estiver faltando
  (capa, sinopse, páginas…) sem mexer em status, nota ou anotações.
- **Leitura coletiva (LC)**: na tela do livro, a etiqueta rápida "LC" marca o
  livro; dentro dela vão o grupo, a data e a hora do encontro e um lembrete por
  notificação nesse horário (pelo WorkManager, que sobrevive a reinícios). Na
  estante, cada livro com LC mostra a etiqueta com a data e o nome do encontro,
  e há um atalho de filtro próprio. As LCs sem data ou com encontro de hoje em
  diante ficam no topo da lista, da mais próxima para a mais distante (dá para
  desligar em Ajustes → Estante). O app pede a permissão de notificação logo
  ao abrir.
- **Compartilhar**: gera uma imagem para o Instagram (story 9:16, feed 4:5 ou
  post 1:1) com a mudança de status ("Terminei de ler", com as estrelas) ou um
  trecho das anotações. Fundos Cerejeira (com pétalas), Pêssego, Natureza,
  Instagram, Papel, Noite ou a capa desfocada; a frase é editável, e capa,
  autor e estrelas podem ser escondidos. No modo Status, a sua avaliação
  escrita aparece logo abaixo das estrelas. Ao mudar o status, o app oferece
  compartilhar. Dá para enviar direto ou salvar em Imagens/MyGrimoire.
- **Estatísticas**: total, lidos no ano, páginas lidas, nota média, livros lidos
  por mês, autores e gêneros mais presentes.
- **Exportar/Importar JSON**: backup da estante e troca com o scanner desktop.
  A importação também aceita o antigo `barcodes.json`.
- **Capa**: se as fontes de dados não trazem capa, ela é procurada à parte,
  inclusive pelo título no Google Books (veja [Busca de capa](#busca-de-capa)).
  Tocar na capa (ou ⋮ → Buscar capa) mostra as capas candidatas de todas as
  fontes para escolher, aceita um link colado e permite remover a capa.
- **Ajustes**:
  - **Atualizações**: procura a última release deste repositório, mostra as
    novidades, baixa o APK e abre o instalador do Android. Pode procurar
    sozinho ao abrir o app; quando há versão nova, a aba Ajustes ganha um aviso.
    Na primeira vez o Android pede para permitir que o app instale atualizações.
  - **Fontes de consulta** e **Busca de capa**: liga e desliga cada base e
    guarda a chave opcional do Google Books.
- **Aparência** (Ajustes): temas **Grimório** (padrão), **Cerejeira**, **Pêssego**, **Natureza**,
  **Instagram** e **Clássico** (e as cores do papel de parede no Android 12+),
  cada um com versão clara e escura; o modo pode seguir o sistema ou ficar
  fixo em claro ou escuro. Os cabeçalhos usam o degradê do tema, e os títulos
  usam fonte com serifa.

### Fontes de consulta

Nenhuma exige chave de API. App e desktop usam as mesmas:

| Fonte | O que traz |
|---|---|
| [Open Library](https://openlibrary.org/developers/api) | dados da edição |
| Open Library Busca | dados da obra: gêneros, capa, ano da primeira edição |
| [Google Books](https://developers.google.com/books) | sinopse, páginas, categorias |
| [BrasilAPI](https://brasilapi.com.br/docs#tag/ISBN) | CBL e Mercado Editorial: título, editora, páginas e sinopse de edições brasileiras |

A ordem de prioridade é a da tabela; em ISBNs brasileiros (978-85 e 978-65) a
BrasilAPI passa para o topo. Os gêneros de todas as fontes são somados (até 5,
sem repetição).

### Busca de capa

A capa é uma etapa separada: se nenhuma fonte de dados trouxer capa, ela é
procurada nesta ordem, parando na primeira que encontrar:

1. **Open Library por ISBN**: capa cadastrada para o ISBN exato.
2. **Busca no Google Books**: pesquisa `título autor` (título sem subtítulo e
   primeiro autor) e usa o primeiro resultado que tiver capa.
3. **Open Library por título**: primeira obra com capa para o título e autor.

Toda capa é conferida antes de ser usada: o endereço precisa devolver uma
imagem de verdade (pelo menos 50×70 px), o que descarta as imagens de "sem
capa" que algumas bases devolvem. Endereços `http` passam para `https`, que o
Android exige.

Cada capa conferida tem a **miniatura salva no aparelho** (até 480 px de altura),
então a estante abre rápido e mostra as capas mesmo sem internet. Ao abrir a
estante, o app busca sozinho, em segundo plano, a capa dos livros que ainda
não têm uma conferida. Um livro sem capa em nenhuma fonte só é procurado de novo
depois de 7 dias. O menu ⋮ → Buscar capas que faltam mostra quantos livros
faltam e busca todos na hora.

Cada etapa pode ser desligada em Ajustes. A busca de imagens do Google em si
não é usada: a página bloqueia acesso automatizado e a API oficial (Custom
Search) foi fechada para novos usuários e será desligada em 1º de janeiro de
2027.

**Chave do Google Books (opcional).** Sem chave, o Google Books tem uma cota
diária compartilhada entre todos os usuários anônimos e às vezes recusa
consultas. Uma [chave gratuita](https://developers.google.com/books/docs/v1/using#APIKey)
resolve: no app, em Ajustes → Busca de capa; no desktop, na variável de
ambiente `GOOGLE_BOOKS_API_KEY`.

### Tecnologias

Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room (SQLite),
CameraX, ML Kit Barcode Scanning (funciona offline), Coil para as capas.

### Compilar

Abra a pasta `android/` no Android Studio, ou pela linha de comando (JDK 17 e
Android SDK instalados):

```bash
cd android
./gradlew assembleDebug        # gera app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # testes unitários
```

Para gerar o APK de release assinado, crie `android/keystore.properties`
(ignorado pelo git) apontando para a sua chave:

```properties
storeFile=/caminho/para/estante-release.jks
storePassword=...
keyAlias=estante
keyPassword=...
```

e rode `./gradlew assembleRelease` (saída em `app/build/outputs/apk/release/`).
Sem esse arquivo o build de release sai sem assinatura.

### Estrutura

```
android/app/src/main/java/io/github/luizfns/estante/
├── data/            Livro e Pasta (entidades), DAOs, EstanteDatabase, LivroApi,
│                    BuscaCapa, LivroRepository, Organizacao (agrupamentos e
│                    formulário de edição), ExportacaoJson, Preferencias
├── ui/biblioteca/   estante com busca, filtros, seleção, pastas e exportação
├── ui/pasta/        conteúdo de uma pasta (do usuário ou automática)
├── ui/editar/       edição das informações do livro
├── ui/scanner/      câmera, AnalisadorIsbn (ML Kit) e painel de resultado
├── ui/detalhe/      status, avaliação, anotações e pastas do livro
├── ui/ajustes/      aparência, atualizações e fontes
├── ui/theme/        temas (Temas.kt) e tipografia
├── ui/estatisticas/ números e gráficos
└── util/Isbn.kt     validação e conversão ISBN-10 → ISBN-13
```

---

## Scanner desktop (Python)

É a versão original do projeto: lê o ISBN pela webcam com OpenCV + pyzbar e
mostra capa, título, autor e gênero sobre a imagem. Os livros agora ficam em um
banco **SQLite** (`desktop/biblioteca.db`) em vez do `barcodes.json`.

### Instalar

```bash
cd desktop
pip install -r requirements.txt
```

No Windows o `pyzbar` já traz a DLL do ZBar. No Linux instale `libzbar0`
(`sudo apt install libzbar0`) e no macOS `brew install zbar`.

### Usar o scanner

```bash
python scanner_isbn.py                 # livros novos entram como "Lido"
python scanner_isbn.py --status QUERO_LER --camera 1
```

Teclas: `q` sai; `1` a `5` mudam o status do último livro lido para
Quero ler, Lendo, Lido, Pausado e Abandonado. Bancos antigos são migrados sozinhos.

### Gerenciar pela linha de comando

```bash
python biblioteca.py importar exemplos/barcodes.json   # traz o JSON antigo
python biblioteca.py listar
python biblioteca.py listar --status LENDO
python biblioteca.py buscar tolkien
python biblioteca.py adicionar 9788535914849 --status QUERO_LER
python biblioteca.py status 9788535914849 LIDO
python biblioteca.py avaliar 9788535914849 5
python biblioteca.py notas 9788535914849 "Releitura em 2026"
python biblioteca.py stats
python biblioteca.py exportar minha_estante.json       # para importar no Android
python biblioteca.py completar                         # preenche sinopse, capa etc. que faltam
python biblioteca.py remover 9788535914849
```

Bancos criados na versão 1.0 ganham a coluna `sinopse` automaticamente ao abrir.

### Testes

```bash
cd desktop
python -m unittest discover -s tests -v
```

---

## Banco de dados

As duas partes usam a mesma tabela `livros` (o app Android tem ainda as tabelas
`pastas` e `livro_pasta`, desde a v1.3):

| Coluna | Tipo | Observação |
|---|---|---|
| `isbn` | TEXT | chave primária, sempre ISBN-13 |
| `titulo`, `autor` | TEXT | obrigatórios |
| `editora`, `ano`, `paginas` | TEXT / INTEGER | opcionais |
| `generos` | TEXT | lista JSON (até 5 vindos das fontes; mais se editados à mão) |
| `capa_url` | TEXT | URL da capa |
| `sinopse` | TEXT | desde a v1.1 |
| `status` | TEXT | `QUERO_LER`, `LENDO`, `LIDO`, `PAUSADO` ou `ABANDONADO` (os dois últimos desde a v1.5) |
| `avaliacao` | INTEGER | 1 a 5, opcional |
| `notas` | TEXT | anotações livres |
| `adicionado_em`, `lido_em` | data | texto ISO 8601 no desktop, milissegundos no Android |
| `lc`, `lc_data`, `lc_nome`, `lc_lembrete` | — | só no Android (v1.5): Leitura Coletiva |
| `pagina_atual`, `progresso` | INTEGER | só no Android (v1.9): página em que parou e percentual lido (0–100) |

Livros sem ISBN usam como chave um id `SEMISBN-…`.

### Formato de exportação

```json
{
  "versao": 1,
  "exportado_em": "2026-12-21T13:00:00Z",
  "livros": [
    {
      "isbn": "9788533608818",
      "titulo": "O Hobbit",
      "autor": "J.R.R. Tolkien",
      "editora": null,
      "ano": null,
      "paginas": null,
      "generos": ["fantasia", "literatura infanto-juvenil"],
      "capa_url": null,
      "sinopse": null,
      "status": "LIDO",
      "avaliacao": 5,
      "notas": null,
      "adicionado_em": "2026-12-21T13:00:00Z",
      "lido_em": "2026-12-21T13:00:00Z"
    }
  ]
}
```

Desde a v1.3 o app também grava as pastas, que o scanner desktop ignora:

```json
"pastas": [ { "nome": "Favoritos", "isbns": ["9788533608818"] } ]
```

e, em cada livro com Leitura Coletiva (v1.5),
`"lc": { "data": "2027-01-15T23:00:00Z", "nome": "Clube", "lembrete": true }`.
Desde a v1.9, os livros com progresso levam `"pagina_atual": 158` e/ou
`"progresso": 61` (o desktop ignora).

Ao importar, livros cujo ISBN já está na estante são mantidos como estão, e as
pastas do arquivo são criadas (ou completadas, se já existirem).

---

## Releases

O workflow do GitHub Actions roda os testes do desktop e do Android e gera um
APK de debug como artefato em cada push e pull request. As releases trazem o
APK de release (minificado com R8 e assinado):

```bash
cd android && ./gradlew assembleRelease
gh release create v1.0.0 app/build/outputs/apk/release/app-release.apk#mygrimoire-v1.0.0.apk
```

## Créditos

Dados dos livros: [Open Library](https://openlibrary.org) (Internet Archive) e
[Google Books](https://books.google.com).
