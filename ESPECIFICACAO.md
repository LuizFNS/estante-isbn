# Especificação do projeto — MyGrimoire

Documento de referência para manter o código, os dados, o visual e os textos
do projeto padronizados. Vale para o app Android e para o scanner desktop.
Ao mudar uma regra descrita aqui, atualize este arquivo no mesmo commit.

Versão de referência: **1.9.0** (versionCode 11, banco Room versão 6).

**Nome:** o app se chama **MyGrimoire** (antes "Estante ISBN"). O nome aparece no
`app_name`, na assinatura da imagem de compartilhar, na pasta de imagens salvas,
no User-Agent, no nome do APK e em Ajustes. O pacote `io.github.luizfns.estante`
e o repositório `estante-isbn` **não mudam**: trocar o pacote impediria a
atualização por cima das versões instaladas.

---

## 1. Visão geral

MyGrimoire cataloga livros pelo código de barras (ISBN) e mantém uma
biblioteca pessoal: status de leitura, avaliação, anotações, pastas,
estatísticas, leitura coletiva e imagens para compartilhar.

| Parte | Pasta | Papel |
|---|---|---|
| App Android | `android/` | Produto principal. Kotlin + Jetpack Compose. |
| Scanner desktop | `desktop/` | Leitor por webcam e linha de comando (Python + SQLite). Compatível com o app pelo JSON de exportação. |

Princípios:

1. **Local primeiro.** Os dados ficam no aparelho (SQLite). A internet só é usada para buscar dados novos de livros, capas e atualizações. Não há conta nem servidor próprio.
2. **Nunca perder o que o usuário escreveu.** Status, avaliação, anotações e LC nunca são sobrescritos por dados vindos das fontes.
3. **Tudo em português do Brasil**: interface, mensagens, nomes de código, commits, README e notas de release.
4. **Simples na tela, completo nos menus**: as ações frequentes ficam visíveis e o resto vai para menus e submenus (seção 7.4).

---

## 2. Stack e arquitetura

### 2.1 Android

| Item | Versão / valor |
|---|---|
| Kotlin | 2.0.20 |
| AGP / Gradle | 8.7.3 / 8.9 (não atualizar o wrapper sem testar) |
| JDK | 17 |
| minSdk / target / compile | 26 / 34 / 34 |
| Compose BOM | 2024.09.02 (Material 3 1.3) |
| Navigation Compose | 2.8.1 |
| Room | 2.6.1 com KSP, esquemas exportados em `app/schemas/` |
| CameraX / ML Kit | 1.3.4 / barcode-scanning 17.3.0 (offline) |
| Coil | 2.7.0 |
| WorkManager | 2.9.1 |
| Release | minify + shrinkResources, assinada (seção 11) |

Pacote: `io.github.luizfns.estante`.

```
EstanteApp            cria o banco, o repositório, as preferências e os lembretes
MainActivity          edge-to-edge, tema, recebe o intent da notificação de LC
data/                 entidades, DAOs, banco, fontes HTTP, repositório, regras puras
  Livro, Pasta        entidades Room
  LivroDao, PastaDao  consultas
  EstanteDatabase     banco "biblioteca.db", migrações
  LivroApi            fontes de dados de livros (em paralelo)
  BuscaCapa           fontes de capa
  Http                utilitários HTTP/JSON, imagemValida(), https()
  LivroRepository     única porta de entrada dos dados para a UI
  Organizacao         agrupamentos, gêneros, normalização, FormLivro (puro, testável)
  ExportacaoJson      formato de backup
  Lembretes           WorkManager + notificação de LC
  Preferencias        SharedPreferences "ajustes" expostas como StateFlow
  Atualizador         releases do GitHub, download e instalação do APK
ui/                   uma pasta por tela: XxxScreen + XxxViewModel
  componentes/        componentes compartilhados (seção 7.5)
  theme/              Theme.kt (tipografia, formas, Estilo) e Temas.kt (paletas)
  EstanteNavHost      rotas e barra inferior
  Fabricas            fábrica única de ViewModels
util/Isbn             validação/conversão de ISBN e ids sem ISBN
```

Regras de arquitetura:

- A UI só fala com o `LivroRepository` (via ViewModel). Nenhuma tela acessa DAO ou HTTP direto.
- ViewModels expõem `StateFlow` e a tela coleta com `collectAsStateWithLifecycle()`.
- Mensagens curtas para o usuário passam por um `StateFlow<String?>` `mensagem`, mostrado em Snackbar e depois limpo com `mensagemExibida()`.
- Lógica que dá para testar sem Android (regras, formatação, parsing) fica em funções puras ou em `companion object`, para entrar nos testes de unidade.
- Os ViewModels são criados por `Fabricas.todas`. Um ViewModel novo deve ser registrado lá.

### 2.2 Desktop

Python 3, `desktop/`: `isbn.py` (validação), `api_livros.py` (fontes),
`banco.py` (SQLite, mesmo esquema da tabela `livros`), `scanner_isbn.py`
(webcam, teclas 1–5 para os status), `biblioteca.py` (CLI: listar, buscar,
adicionar, status, avaliar, notas, completar, remover, stats, exportar,
importar). Testes em `desktop/tests` (pytest).

---

## 3. Modelo de dados

### 3.1 Tabela `livros` (entidade `Livro`)

| Coluna | Tipo | Regra |
|---|---|---|
| `isbn` | TEXT PK | ISBN-13 normalizado, ou `SEMISBN-<12 hex>` para livros sem ISBN |
| `titulo` | TEXT | obrigatório, único campo exigido no cadastro manual |
| `autor` | TEXT | vários autores separados por vírgula |
| `editora`, `ano`, `paginas` | opcionais | |
| `generos` | TEXT (JSON) | lista de strings; o conversor tolera JSON inválido (vira lista vazia) |
| `capa_url` | TEXT | sempre `https` (seção 4.3) |
| `sinopse` | TEXT | |
| `status` | TEXT | `QUERO_LER`, `LENDO`, `LIDO`, `PAUSADO`, `ABANDONADO` |
| `avaliacao` | INTEGER | 1–5 ou nulo |
| `notas` | TEXT | anotações livres |
| `adicionado_em`, `lido_em` | INTEGER (ms) | `lido_em` é preenchido ao virar LIDO |
| `lc`, `lc_data`, `lc_nome`, `lc_lembrete` | | leitura coletiva (seção 4.6) |
| `tem_capa` | INTEGER 0/1 | **uso interno, não aparece na tela**: capa conferida e miniatura salva (seção 4.3) |
| `capa_local` | TEXT | caminho da miniatura em `files/capas/`; não vai para o backup JSON |
| `capa_verificada_em` | INTEGER (ms) | última busca de capa; `Long.MAX_VALUE` (`CAPA_NUNCA_BUSCAR`) = o usuário removeu a capa |
| `pagina_atual` | INTEGER | página em que a leitura parou (v1.9, seção 4.8) |
| `progresso` | INTEGER 0–100 | percentual lido (v1.9); calculado pela página quando há o total de páginas |

### 3.2 Status de leitura

| Enum | Rótulo | Frase (compartilhar) | Selo (cor) |
|---|---|---|---|
| QUERO_LER | Quero ler | Entrou na minha lista | secondaryContainer |
| LENDO | Lendo | Comecei a ler | tertiary |
| LIDO | Lido | Terminei de ler | primary |
| PAUSADO | Pausado | Dei uma pausa em | surfaceVariant |
| ABANDONADO | Abandonado | Abandonei | errorContainer |

Um status novo exige mudanças em: `StatusLeitura` (Android), `STATUS`/`ROTULOS` e o CHECK da tabela (desktop, com migração), o `SeloStatus`, a tecla do scanner desktop, o README e esta tabela.

### 3.3 Pastas

- `pastas(id, nome UNIQUE, criada_em)` e `livro_pasta(pasta_id, isbn)`, com chaves estrangeiras em cascata (excluir um livro ou uma pasta apaga os vínculos, nunca os livros).
- **Pastas automáticas** não ficam no banco: são calculadas na hora por gênero, autor, editora ou década (`Organizacao.agrupar`).
- "Criar pastas por gênero" usa **só o 1º e o 2º gênero** de cada livro.

### 3.4 Migrações

- Toda mudança de esquema sobe `EstanteDatabase.version`, ganha uma `Migration` explícita e gera um novo `app/schemas/.../N.json`, que é commitado.
- O SQL da migração tem que bater exatamente com o JSON do esquema (tipos, `NOT NULL`, `DEFAULT`). Confira antes do release.
- `fallbackToDestructiveMigration` é proibido: o banco guarda dados do usuário.
- No desktop, `banco._migrar()` reconstrói a tabela quando o CHECK de status muda.

### 3.5 Formato de exportação (JSON)

Formato documentado no README ("Formato de exportação"). Regras:
- Os campos em `snake_case` são iguais às colunas.
- `pastas` é um array de `{nome, livros:[isbn]}`.
- `lc` é um objeto opcional `{data, nome, lembrete}`.
- `pagina_atual` e `progresso` (v1.9) só aparecem quando preenchidos; na importação, valores fora da faixa são descartados.
- A importação **não sobrescreve** livros que já existem, aceita o antigo `barcodes.json` e reagenda os lembretes.
- Mudou o formato? Mantenha a leitura dos formatos antigos e atualize `ExportacaoJsonTest`.

---

## 4. Regras de negócio

### 4.1 ISBN

- Aceita ISBN-10 e ISBN-13. Converte para 13 e valida o dígito verificador (`util/Isbn`).
- Livros sem ISBN recebem `Isbn.novoIdSemIsbn()` e aparecem como "Sem ISBN" (`Isbn.rotulo`). Use `temIsbn()` antes de mandar um id a uma fonte.
- O ISBN entra nas rotas com `Uri.encode`.

### 4.2 Busca de dados

1. Primeiro o banco local. Se o livro já existe, nada é buscado.
2. As fontes ativas (`Fonte`: Open Library, Open Library Busca, Google Books, BrasilAPI) rodam **em paralelo**. Cada campo vem da primeira fonte que o tiver.
3. Erro de rede vira `IOException` com mensagem em português. Um 404 significa "não encontrado".
4. Na busca por nome, os resultados do Google Books e da Open Library são combinados (`juntarResultados`): sem duplicatas por ISBN ou por título + 1º autor, e as edições brasileiras (97885/97865) vêm primeiro.
5. A chave do Google Books é opcional (Ajustes); sem chave, a cota é a anônima.

### 4.3 Capas

- **Toda capa é validada** com `Http.imagemValida`. Exige:
  - HTTP 200 com tipo `image/*`;
  - imagem de pelo menos 50×70 px. Isso descarta as imagens de "sem capa" de algumas bases.
- **Toda URL passa por `https()`**: troca http→https (o Android bloqueia cleartext) e tira `&edge=curl` do Google.
- **Ordem da busca separada** (`FonteCapa`): Open Library por ISBN, depois Google Books por "título autor", depois Open Library por título.
- **Correção pelo usuário:**
  - na tela do livro, a capa abre o seletor de candidatas (todas as fontes, validadas em paralelo, até 12), com opção de colar link e de remover;
  - na estante, ⋮ → "Buscar capas que faltam (n)" mostra o contador e busca todos os livros sem a tag, na hora.
- **Tag e miniatura (v1.8):**
  - `tem_capa` só vira 1 quando a imagem foi baixada e validada e a miniatura (`Miniaturas`, até 480 px, JPEG 85) foi salva em `files/capas/<isbn>-<hora>.jpg`. A hora no nome evita que o cache do Coil mostre a capa antiga.
  - As telas mostram `Livro.imagemCapa`: a miniatura local se houver, senão a URL. A imagem de compartilhar usa a URL (mais resolução) e, sem internet, a miniatura.
  - **Contador:** `LivroDao.contarSemCapa()` conta os livros com `tem_capa = 0`, fora os que o usuário deixou sem capa de propósito.
  - **Busca automática:** cada vez que a estante aparece, se o contador for maior que 0, a busca roda em segundo plano. Um livro procurado sem sucesso espera `ESPERA_CAPA` (7 dias) para a próxima tentativa automática. A busca manual ignora essa espera.
  - Trocar o endereço da capa (edição ou "completar dados") zera a tag e a miniatura no próprio UPDATE. A capa escolhida pelo usuário baixa a miniatura na hora. Remover a capa grava `CAPA_NUNCA_BUSCAR`.
  - Se o arquivo da miniatura sumir (o backup do Android leva só o banco), `conferirMiniaturas()` tira a tag e o livro volta para a fila.
  - Remover o livro apaga a miniatura.
- Raspar a busca de imagens do Google é **proibido**: a página bloqueia acesso automatizado e a API Custom Search está sendo desligada.

### 4.4 Gravação

- Toda alteração do usuário é um **UPDATE direcionado de colunas**: `definirStatus`, `definirAvaliacao`, `definirNotas`, `definirDados`, `definirLc`, `definirCapa`. Nunca regrave a linha inteira a partir de uma cópia em memória, que pode estar desatualizada.
- "Completar dados pelas fontes" relê a linha depois da rede e só preenche campos vazios.
- Ao virar LIDO, `lido_em` é preenchido.

### 4.5 Scanner

- **Leitura:** um código só é aceito depois de lido em **3 quadros seguidos** (`ConfirmadorLeitura`) e de passar no dígito verificador. Códigos que não são ISBN são ignorados.
- **Repetição:** o mesmo código continua ignorado (`ignorado`) até a câmera deixar de ver qualquer código. Assim o livro seguinte é lido mesmo que a câmera já estivesse apontada para ele.
- **Lista de recentes:** um livro que já está nela é **ignorado em silêncio** (`ScannerViewModel.jaEscaneado`). A exceção são os itens com erro de conexão, que podem ser lidos de novo.
- **Vibração:** só quando a leitura é aceita.
- **Escaneamento rápido** (status automático em Ajustes): adiciona sem confirmar e mostra os últimos N (5/10/20/50) com ações de mudar status, desfazer e preencher.

### 4.6 Leitura coletiva (LC)

- A etiqueta "LC" no livro guarda nome do grupo, data/hora e o lembrete.
- O lembrete usa WorkManager com trabalho único `lc-<isbn>` (REPLACE), canal `leitura_coletiva` e ícone `ic_grimorio`. Ao tocar na notificação, o livro abre (extra `EXTRA_ABRIR_LIVRO`).
- Remover o livro ou tirar a LC cancela o lembrete. Importar reagenda.
- No Android 13+, o app pede a permissão de notificação **logo ao abrir** (`MainActivity`, só enquanto não foi concedida). Ligar o lembrete pede de novo, se preciso.
- **Na listagem**, o `CartaoLivro` mostra `LinhaLc`: o selo "LC" com a data/hora e o nome (`textoLc`: "12/01 19:30 · Clube"; sem a hora quando o horário é meia-noite). A cor é `tertiary` para encontros futuros e `onSurfaceVariant` para os que já passaram.
- **Prioridade (configurável, `lc_primeiro`, ligada por padrão):** na estante, as LCs sem data ou com encontro a partir do início do dia de hoje vêm primeiro, da data mais próxima para a mais distante e depois as sem data. O resto segue a ordenação escolhida (`Organizacao.priorizarLc`).

### 4.8 Progresso da leitura

- O leitor informa **a página** ou **o percentual** (`EntradaProgresso.Pagina` / `.Percentual`), no `DialogoProgresso`.
- `LivroRepository.calcularProgresso` decide o que gravar:
  - pela página: a página (limitada a 0…total) e o percentual calculado, se o livro tiver `paginas`; senão, só a página;
  - pelo percentual: o percentual (0–100) e a página nula;
  - "Limpar": os dois nulos.
- Na tela, use `Livro.percentualLido` (o gravado ou, se faltar, o calculado pela página) e `textoProgresso` ("61% · pág. 158 de 256").
- A gravação é um UPDATE só dessas duas colunas (`definirProgresso`). Mudar o status **não** mexe no progresso.
- O cartão "Progresso" aparece na tela do livro (layout Grimório) quando o status é Lendo ou Pausado, ou quando já há progresso.

### 4.7 Atualizações

`Atualizador` consulta a última release de `LuizFNS/estante-isbn`, compara com
o versionName, baixa `mygrimoire-<versão>.apk` e abre o instalador. Por isso
**todo release precisa ter um único APK anexado e a mesma assinatura** (seção 11).

---

## 5. Navegação

Barra inferior (`Aba`): **Estante** (`biblioteca`), **Escanear** (`scanner`),
**Estatísticas** (`estatisticas`), **Ajustes** (`ajustes`).

| Rota | Tela |
|---|---|
| `livro/{isbn}` | Detalhe do livro |
| `livro/{isbn}/editar` | Edição dos dados |
| `livro/{isbn}/compartilhar?modo={modo}` | Gerador de imagem |
| `pasta/{tipo}/{chave}` | Livros de uma pasta (manual ou automática) |
| `buscar` | Adicionar por nome |
| `novo?isbn={isbn}&titulo={titulo}` | Cadastro manual |

Regras:
- Voltar usa `voltarDe(entrada)`, que só faz `pop` se a entrada estiver RESUMED. Isso evita tela em branco com dois toques rápidos.
- Trocar de aba usa `irParaAba` (salva e restaura o estado).
- Rotas novas usam helpers (`rotaNovo`, `rotaPasta`) em vez de concatenar strings na tela.

---

## 6. Texto e linguagem

- **Português do Brasil**, tom acolhedor e direto, sem jargão técnico. Fale com o usuário na 2ª pessoa implícita ("Escaneie o código…", "Toque para preencher").
- **Rótulos:** primeira letra maiúscula e o resto minúsculo ("Buscar capas que faltam", não "Buscar Capas Que Faltam").
- **Mensagens de resultado** no passado e curtas: "Capa atualizada", "3 capas encontradas", "Não foi possível buscar as capas".
- **Erros:** dizer o que fazer ("Sem conexão. Verifique a internet e tente de novo.").
- **Plurais** com helper: `quantidade(n)` → "1 livro" / "n livros".
- **Ações destrutivas** pedem confirmação com `DialogoConfirmar`. O título é uma pergunta ("Remover 3 livro(s)?") e o texto explica o que some e o que fica.
- **`contentDescription`:** obrigatório em ícones que são botões. Fica `null` em ícones decorativos ao lado de texto.
- **Código:** nomes de classes, funções e variáveis em português, sem acento (`buscarCapasFaltando`, `Livro`, `aoClicar`). Termos técnicos do framework ficam em inglês. Callbacks começam com `ao` (`aoClicar`, `aoFechar`, `aoMudar`).

---

## 7. Design system

### 7.1 Temas

`Tema`: **Grimório** (padrão desde a v1.9), **Cerejeira**, **Pêssego**, **Natureza**, **Instagram**,
**Clássico** e **Do sistema** (cores dinâmicas no Android 12+). Cada um tem
versão clara e escura; `ModoEscuro` = Automático / Claro / Escuro.

Cada `Paleta` (`ui/theme/Temas.kt`) define:
- o `ColorScheme` claro e escuro, montado com `claro()`/`escuro()` a partir de primária, secundária, terciária, fundo e texto. As superfícies recebem um leve tom da primária;
- o **degradê do cabeçalho** (`degradeClaro`/`degradeEscuro`) e a cor do texto sobre ele (`sobreDegrade`), expostos por `LocalEstilo`;
- a `amostra`: as 3 cores do seletor de tema.

| Tema | Primária (claro) | Fundo (claro) | Degradê (claro) |
|---|---|---|---|
| Grimório | `#8A5A10` (escuro: `#E8B954`) | `#F4ECDA` (escuro: `#15102A`) | `#EBD9AE → #F1E4C6 → #F4ECDA` (escuro: `#4A1F45 → #261A44 → #15102A`) |
| Cerejeira | `#B4386B` | `#FFF7F9` | `#FFC6D9 → #FFE4EC → #FFF7F9` |
| Pêssego | `#B5562D` | `#FFF8F4` | `#FFC9A8 → #FFE3D2 → #FFF8F4` |
| Natureza | `#3F6B3A` | `#F7FAF0` | `#C3E6B4 → #E2F1D8 → #F7FAF0` |
| Instagram | `#C13584` | `#FFF8FB` | `#833AB4 → #C13584 → #E1306C → #F56040 → #FCAF45` |
| Clássico | `#6B3F1F` | `#FBF7F2` | `#E9CDB5 → #F5E8DC → #FBF7F2` |

Regras:
- **Nunca use cor fixa em tela.** Use `MaterialTheme.colorScheme.*` ou `LocalEstilo.current`. Há duas exceções:
  - as estrelas de avaliação (âmbar);
  - a imagem de compartilhar, que tem paleta própria (seção 8).
- No Grimório, as superfícies são definidas à mão (índigo no escuro, papel no claro) em vez de tingidas pela primária, e o `error` do escuro é `#FF7A6E`, para "Abandonado" não se confundir com o rosé de "Quero ler".
- Tema novo = nova `Paleta` em `Temas.kt`, entrada em `Tema` com rótulo e descrição, e a linha na tabela acima.

### 7.2 Tipografia

- **Títulos com serifa** (`FontFamily.Serif`, SemiBold): display, headline e `titleLarge`. Dão a "cara de livro".
- **Corpo sem serifa** (padrão do sistema). `titleMedium` é SemiBold.
- Use sempre os estilos do `MaterialTheme.typography`, nunca `fontSize` solto:

| Uso | Estilo |
|---|---|
| Título do cabeçalho | `headlineSmall` |
| Título de seção, de painel ou de diálogo | `titleLarge` / `titleMedium` |
| Rótulo de grupo em formulários e filtros | `titleSmall` ou `labelLarge` na cor `primary` |
| Texto auxiliar e dicas | `bodySmall` em `onSurfaceVariant` |
| Selos | `labelSmall` |

### 7.3 Formas e espaçamento

| Forma | Raio | Uso |
|---|---|---|
| extraSmall | 8 dp | capas (`Capa`), bordas de seleção de capa |
| small | 12 dp | campos pequenos |
| medium | 16 dp | cartões |
| large | 24 dp | cartões de destaque, prévia de imagem, painéis |
| extraLarge | 32 dp | folhas grandes |
| pílula | `RoundedCornerShape(50)` | campo de busca, selos de status e LC |

Espaçamentos (múltiplos de 4 dp):
- **Margem lateral das telas:** 16 dp. A grade de livros usa 12 dp.
- **Entre chips e botões em linha:** 8 dp.
- **Entre seções de formulário:** 14 dp.
- **Folga no fim de listas com FAB:** 96 dp, para o botão não cobrir o último item.
- **Grade de livros:** `GridCells.Adaptive(112.dp)`, 8 dp na horizontal e 12 dp na vertical.
- **Grade de pastas:** `Adaptive(150.dp)` com 12 dp.
- **Capa:** proporção 2:3, sombra de 3 dp (6 dp em destaque).

### 7.4 Hierarquia de ações (padrão de menus)

Toda tela segue esta ordem de importância:

1. **Ação principal da tela:** visível, como botão grande ou FAB ("Adicionar" na estante clássica, o botão dourado de escanear no layout Grimório, "Compartilhar leitura" no livro, "Compartilhar"/"Salvar" no compartilhamento).
2. **Ações frequentes:** no máximo **2 ícones** no cabeçalho (ex.: no livro, Compartilhar e Editar).
3. **Ações ocasionais:** no menu **⋮** (`MoreVert`).
4. **Ações raras ou agrupáveis:** em **submenus** dentro do ⋮, com `›` (`KeyboardArrowRight`) e item "voltar" no topo (`VoltarSubmenu`). Exemplos: "Organizar pastas" e "Backup".
5. **Ações destrutivas:** por último, depois de um `HorizontalDivider`, e sempre com confirmação.

Filtros:
- **Atalhos visíveis:** só os filtros mais usados, como FilterChips (Todos / Lendo / Quero ler / Lido / LC; o LC só aparece se algum livro tiver a etiqueta).
- **Painel "Filtros"** (`ModalBottomSheet`): todo o resto, inclusive a ordenação.
- **Busca recolhida:** uma lupa (`FilledTonalIconButton`) no fim da linha Livros/Pastas. Ao tocar, o campo surge com animação, ocupa a linha inteira, recebe o foco e empurra o restante para baixo. O ✕ (ou o voltar) fecha e limpa a busca.
- **Filtros ativos que não estão nos atalhos:** aparecem como `InputChip` com ✕, para tirar com um toque.

Seleção múltipla:
- O **toque longo** seleciona. Com a seleção ativa, o cabeçalho vira `BarraSelecao` (fundo `primaryContainer`, ✕ para cancelar, ações em ícones).
- O botão voltar do sistema limpa a seleção.

### 7.5 Componentes compartilhados (`ui/componentes/Componentes.kt`)

| Componente | Uso |
|---|---|
| `CabecalhoDegrade` | Cabeçalho das telas principais: degradê do tema, título serifado, subtítulo, ações e conteúdo `abaixo` (busca, segmentos). |
| `BarraSelecao` | Cabeçalho durante a seleção múltipla. |
| `Capa` | Imagem da capa (Coil). Normaliza com `https()` e mostra o título quando não há imagem. Use sempre este componente para capas. |
| `CartaoLivro` | Item da grade: capa 2:3, selo de status embaixo à esquerda, selo LC em cima à esquerda, título, autor e estrelas de 14 dp. |
| `CartaoPasta` | Pasta com leque de até 3 capas e contagem. |
| `SeloStatus`, `SeloLc` | Pílulas de status e de LC (cores da seção 3.2). |
| `Estrelas` | Avaliação 1–5. Fica editável quando recebe `aoMudar`. |
| `BotaoMudarStatus` | Menu "Marcar como" para seleção múltipla. |
| `DialogoConfirmar`, `DialogoNomePasta`, `DialogoPastas` | Diálogos padrão. |
| `quantidade(n)` | Plural "livro/livros". |

Antes de criar um componente novo, veja se um destes serve. Um componente
usado em mais de uma tela vai para `Componentes.kt`.

### 7.6 Ícones

**Ícone do app** (`res/drawable/ic_launcher_foreground.xml`, ícone adaptativo):
- grimório de couro vinho (`#7B2D4F`, lombada `#56193A`) com páginas creme (`#F3E6C8`);
- moldura, cantoneiras e estrela de 4 pontas douradas (`#F2C14E`);
- três brilhos (`#FFE08A`) sobre o fundo noturno `#241A3D` (`icone_fundo`).

A versão monocromática (`ic_grimorio.xml`, um livro com estrela vazada) serve
para a notificação e existe também em Compose como `Icones.Grimorio`.

Material Icons (`Icons.Filled.*`, `Icons.AutoMirrored.Filled.*` para os
direcionais). Significados fixos:

| Ícone | Uso |
|---|---|
| `Icones.Grimorio` (próprio, `ui/theme/Icones.kt`) | Estante, capa ausente, estante vazia |
| `QrCodeScanner` | Escanear |
| `Search` | Buscar |
| `Add` | Adicionar |
| `MoreVert` | Mais opções |
| `Tune` | Filtros |
| `Image` | Capa |
| `Share` | Compartilhar |
| `Edit` | Editar |
| `Delete` | Remover ou excluir |
| `CreateNewFolder` / `Folder` | Pastas |
| `Bookmarks` | Status |
| `FileUpload` / `FileDownload` | Exportar / Importar |
| `Close` | Fechar ou cancelar |

### 7.7 Layouts: Grimório (padrão) e clássico

Desde a v1.9 há dois layouts. O clássico é o da v1.8 e **não deve mudar**: é a
opção de quem prefere as telas antigas (Ajustes → Aparência → "Usar o layout
antigo", preferência `layout_classico`).

- `EstanteTheme(layoutNovo = …)` expõe `LocalLayoutNovo`. As telas que diferem leem esse valor e escolhem o ramo; o resto (ViewModels, diálogos, menus) é compartilhado.
- Ligar o clássico troca o tema Grimório por Cerejeira; desligar faz o inverso. Outros temas ficam como estão (`AjustesViewModel.definirLayoutClassico`).
- **Onde os layouts diferem:**
  - **Barra de baixo:** pílula flutuante (Estante, Estatísticas, Ajustes) + botão dourado redondo de escanear (`BarraGrimorio`). Toque abre o scanner; toque longo abre "Escanear código", "Buscar por nome" e "Cadastrar à mão". Não há o botão "Adicionar".
  - **Estante:** `CabecalhoGrimorio` (✦ MYGRIMOIRE, título grande, lupa tonal e ⋮). Rolam junto com a grade: `CartaoProximaLc` (`Organizacao.proximaLc`), `PrateleiraLendo` (`Organizacao.lendoAgora`), `AbasGrimorio` (Livros/Pastas + Filtros) e os `ChipGrimorio` com o ponto da cor do status. O livro é o `CartaoLivroGrimorio`: a fita de marcador no canto mostra o status e, se Lendo, uma barra de progresso na capa.
  - **Livro:** capa grande sobre ela mesma desfocada (blur no Android 12+), status em `SeletorStatusGrimorio`, `CartaoProgresso`, LC, anotações em cartão e "Compartilhar leitura" fixo embaixo. A barra de cima é transparente e ganha fundo ao rolar.
- **Cor de cada status no Grimório** (`corStatus`): Lido `primary`, Lendo `tertiary`, Quero ler `secondary`, Pausado `outline`, Abandonado `error`.
- Os componentes do Grimório ficam em `ui/componentes/Grimorio.kt`, e o layout clássico não usa nenhum deles.

---

## 8. Imagem de compartilhamento

Desenhada com `android.graphics` (`GeradorImagem.gerar`). Não depende de uma tela aberta.

- **Formatos:**
  - Story 1080×1920;
  - Feed 4:5 1080×1350;
  - Post 1:1 1080×1080 (a versão compacta reduz fontes e espaços).
- **Fundos:**
  - Cerejeira (com pétalas), Pêssego, Natureza, Instagram e Papel, com cartão claro;
  - Noite e Capa (a capa desfocada), com cartão escuro.
- **Cartão central:** raio de 56 px, margem interna de 64 px, sombra suave.
- **Modo Status, de cima para baixo:**
  1. capa;
  2. frase do status em maiúsculas espaçadas, na cor de destaque do fundo;
  3. título serifado em negrito (o tamanho diminui até caber);
  4. autor;
  5. estrelas em âmbar `#F2A900`;
  6. **avaliação escrita entre aspas, em itálico serifado, logo abaixo das estrelas**.
- **Modo Anotação, de cima para baixo:** capa menor, aspas grandes, trecho em itálico serifado, "— título" e autor.
- **Assinatura:** "✦ MYGRIMOIRE ✦" centralizada no rodapé.
- **Arquivos:**
  - compartilhar: PNG em `cache/compartilhar/` via FileProvider;
  - salvar: em `Imagens/MyGrimoire` (MediaStore).
- O último fundo escolhido fica salvo em `estilo_compartilhar`.

---

## 9. Preferências (`SharedPreferences "ajustes"`)

| Chave | Conteúdo |
|---|---|
| `fontes` / `fontes_capa` | fontes de dados e de capa ativas (todas por padrão) |
| `chave_google_books` | chave opcional do Google Books |
| `verificar_atualizacao` | procurar versão nova ao abrir (padrão: sim) |
| `tema` / `modo_escuro` | aparência (tema padrão: Grimório) |
| `layout_classico` | usar o layout da v1.8 (padrão: não) |
| `status_automatico` | status do escaneamento rápido (nulo = desligado) |
| `recentes_scanner` | tamanho da lista de recentes (padrão 10) |
| `estilo_compartilhar` | último fundo da imagem |
| `lc_primeiro` | LCs ativas no topo da estante (padrão: sim) |

Uma preferência nova ganha uma constante no `companion` de `Preferencias`, um
`StateFlow` e uma linha nesta tabela.

---

## 10. Padrões de código

- **Coroutines:**
  - rede e disco em `Dispatchers.IO` (no repositório);
  - desenho de imagem em `Dispatchers.Default`.
- **Cancelamento:** ao capturar `Exception` em coroutine, relance a `CancellationException`. Não use `runCatching` dentro de transação Room.
- **Transações:** operações em lote ou de várias tabelas usam `db.withTransaction`.
- **Estado de tela:**
  - diálogos e painéis usam `rememberSaveable` quando devem sobreviver à rotação;
  - menus usam `remember`.
- **Avisos de compilação:** o build deve sair sem warnings. Use as versões `AutoMirrored` de ícones direcionais.
- **Comentários em português:**
  - explicam o *porquê*, não o *quê*;
  - em KDoc, evite a sequência `/*` (por exemplo, "image/*"): o Kotlin a trata como abertura de comentário aninhado e a compilação quebra.
- **Rede:**
  - toda conexão passa por `Http.abrir`, com timeouts de 8 s e User-Agent `MyGrimoire (Android)`;
  - nada de bibliotecas HTTP extras.
- **Proibido:**
  - raspar páginas que bloqueiam automação;
  - mandar dados pessoais do usuário a terceiros;
  - commitar chaves ou `keystore.properties`.

---

## 11. Testes, build e release

### 11.1 Testes

- **Android:** `./gradlew testDebugUnitTest` (JUnit 4, `org.json` real para os parsers). Hoje são 34 testes:
  - `IsbnTest`, `FontesEAtualizacaoTest`, `BuscaCapaTest`, `OrganizacaoTest`;
  - `FormLivroTest`, `ExportacaoJsonTest`, `ConfirmadorLeituraTest`;
  - `NovidadesV15Test`, `NovidadesV16Test`, `NovidadesV18Test`, `CadastroTest`.
- **Desktop:** `cd desktop && python -m pytest -q` (12 testes).
- Toda regra nova em função pura ganha teste. Correções de bug ganham um teste que reproduz o bug, quando possível.
- O app não tem testes instrumentados: valide no aparelho as mudanças de tela, câmera e notificação.

### 11.2 Versão

- `versionCode` sobe 1 a cada release. `versionName` segue SemVer:
  - **minor** para funcionalidades;
  - **patch** para ajustes e correções.
- Tag `vX.Y.Z` igual ao `versionName`.

### 11.3 Assinatura

- A chave de assinatura fica **fora do repositório**. `android/keystore.properties` está no `.gitignore`.
- **Todas as versões são assinadas com o mesmo certificado.** Sem isso, o Android recusa a atualização por cima e o atualizador do app quebra.
  - SHA-256: `83fcd8c13074d53206916152527648a1aca2324704e836803b42437f13c22f5f`

### 11.4 Checklist de release

1. Atualizar `versionCode`/`versionName` em `android/app/build.gradle.kts`.
2. Atualizar o README (funcionalidades) e esta especificação, se alguma regra mudou.
3. `./gradlew testDebugUnitTest assembleRelease` sem falhas e sem warnings, e os testes do desktop.
4. Conferir o APK:
   - `aapt2 dump badging` mostra a versão certa;
   - `apksigner verify --print-certs` mostra o SHA-256 acima.
5. Commit em português, terminando com a linha de coautoria. Depois `git push`.
6. `git tag vX.Y.Z` e `git push origin vX.Y.Z`.
7. `gh release create vX.Y.Z <apk> --title "vX.Y.Z: resumo"`, com notas em português ("## Novidades", agrupadas por área, e a lembrança de instalar por cima ou usar Ajustes → Atualizações).
8. Conferir com `gh api repos/LuizFNS/estante-isbn/releases/latest` que o APK está anexado.

Observação: `.github/` (workflow de CI) não está versionado, porque o token do
`gh` não tem o escopo `workflow`. Para versionar, rode `gh auth refresh -s workflow`.

---

## 12. Checklist para uma funcionalidade nova

- [ ] Os dados novos têm migração, esquema exportado, exportação/importação JSON e equivalente no desktop (se fizer sentido)?
- [ ] As gravações são UPDATEs direcionados?
- [ ] A ação está no nível certo da hierarquia (seção 7.4)?
- [ ] As cores vêm do tema e os textos seguem a seção 6?
- [ ] Ações destrutivas pedem confirmação?
- [ ] Ícones-botão têm `contentDescription`?
- [ ] A regra pura tem teste?
- [ ] O README e esta especificação estão atualizados?
