# Sistema Mec — Documentação Técnica para Apresentação

> **Projeto:** Aplicativo Android para gestão de oficinas mecânicas  
> **Pacote:** `com.joaomarcos.sistemamec`  
> **Curso:** Análise e Desenvolvimento de Sistemas — PDM  
> **Uso:** Base para slides — cada seção corresponde a um ou mais slides

---

## Slide 1 — Visão Geral do Projeto

### O que é o Sistema Mec?

Aplicativo **Android nativo** para oficinas mecânicas gerenciarem:

| Módulo | Função |
|--------|--------|
| **Clientes** | Cadastro de clientes (nome, telefone, e-mail) |
| **Veículos** | Cadastro de veículos vinculados ao cliente |
| **Ordens de Serviço (OS)** | Abertura, peças, serviços, fechamento e pagamento |
| **Gestão** | Dashboard financeiro, gráficos e relatório PDF |
| **Configurações** | Dados da empresa (logo, CNPJ) e consulta de placa |

### Por que um app Android?

- **Praticidade:** o mecânico usa o celular na oficina, sem depender de computador
- **Offline:** dados salvos localmente no aparelho (SQLite)
- **Compartilhamento rápido:** orçamentos em PDF via WhatsApp

### Fluxo principal do usuário

```
Login → Clientes → Veículos → Ordem de Serviço → Gestão → Exportar PDF
                         ↓
              Consulta placa / Foto OCR
```

---

## Slide 2 — Linguagens e Tecnologias

### Linguagem principal: **Kotlin**

Kotlin é a linguagem oficial recomendada pelo Google para Android. Foi escolhida por ser:

- **Moderna e concisa** — menos código que Java
- **Segura** — null safety reduz erros em tempo de execução
- **Prática** — coroutines facilitam operações assíncronas (banco, rede, PDF)

### Plataforma: **Android nativo**

| Item | Valor |
|------|-------|
| minSdk | 24 (Android 7.0+) |
| targetSdk | 35 |
| JVM | 17 |
| Build | Gradle Kotlin DSL |

### Arquitetura da interface

- **Activities** — telas completas (Login, Detalhe da OS, Nova OS)
- **Fragments** — abas da tela principal (Clientes, Veículos, OS, Gestão)
- **Material Design** — componentes visuais padronizados do Google

**Print sugerido:** `MainActivity.kt` — navegação entre abas

```kotlin
// MainActivity.kt — linhas 77-83
private fun createFragment(menuId: Int): Fragment = when (menuId) {
    R.id.nav_veiculos -> VeiculosFragment()
    R.id.nav_os -> OSFragment()
    R.id.nav_gestao -> GestaoFragment()
    R.id.nav_api -> ApiConfigFragment()
    else -> ClientesFragment()
}
```

---

## Slide 3 — Bibliotecas e Por Que Foram Usadas

Todas as bibliotecas foram escolhidas por serem **práticas, populares e fáceis de integrar** no ecossistema Android.

### Dependências principais (`app/build.gradle.kts`)

| Biblioteca | Versão | Para quê? | Por que essa? |
|------------|--------|-----------|---------------|
| **Room** | 2.6.1 | Banco SQLite local | Padrão oficial Android; SQL tipado, sem SQL manual |
| **OkHttp** | 4.12.0 | Requisições HTTP | Cliente HTTP leve e confiável |
| **Jsoup** | 1.17.2 | Parse de HTML | Extrai dados da consulta de placa (Ke Placa) |
| **ML Kit Text Recognition** | 16.0.1 | OCR da placa | Google, roda no aparelho, sem servidor |
| **MPAndroidChart** | 3.1.0 | Gráficos | Biblioteca Android mais usada para charts |
| **iText html2pdf** | 5.0.5 | Geração de PDF | HTML → PDF com CSS; layout profissional fácil |
| **Material Components** | 1.12.0 | UI moderna | Botões, toolbars, bottom navigation |
| **Coroutines** | 1.8.1 | Async/await | Evita travar a interface durante I/O |
| **Conscrypt** | 2.5.3 | TLS/SSL | Corrige HTTPS em emuladores antigos |

**Print sugerido:** bloco `dependencies { }` em `app/build.gradle.kts` (linhas 53–84)

```kotlin
// app/build.gradle.kts — trecho das bibliotecas principais
implementation("androidx.room:room-runtime:2.6.1")
implementation("com.squareup.okhttp3:okhttp:4.12.0")
implementation("org.jsoup:jsoup:1.17.2")
implementation("com.google.mlkit:text-recognition:16.0.1")
implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
implementation("com.itextpdf:html2pdf:5.0.5")
```

---

## Slide 4 — Banco de Dados (Room / SQLite)

### O que faz?

Persiste **todos os dados localmente** no celular. Não precisa de internet nem servidor.

### Tabelas

| Entidade | Conteúdo |
|----------|----------|
| `UserEntity` | Usuários do app (login) |
| `ClienteEntity` | Clientes da oficina |
| `VeiculoEntity` | Veículos (marca, modelo, placa, ano, cor) |
| `OrdemServicoEntity` | OS (status, data, total, pago) |
| `ServicoEntity` | Mão de obra vinculada à OS |
| `PecaEntity` | Peças/produtos vinculados à OS |

### Classe principal: `AppDatabase`

**Arquivo:** `app/src/main/java/.../data/db/AppDatabase.kt`

**Função `getInstance()`** — padrão Singleton: garante uma única conexão com o banco.

```kotlin
// AppDatabase.kt — linhas 57-67
fun getInstance(context: Context): AppDatabase {
    return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            DB_NAME
        )
            .addMigrations(MIGRATION_1_2)
            .build()
            .also { INSTANCE = it }
    }
}
```

**Por que Room?** Abstrai SQL, gera código em compile-time, integra com coroutines — prático e seguro.

---

## Slide 5 — Exportação de PDF (Orçamento da OS)

### Por que PDF?

- **Padrão universal** — qualquer cliente abre no celular ou computador
- **Profissionalismo** — orçamento formatado com logo e dados da empresa
- **Praticidade** — envio direto pelo **WhatsApp** sem imprimir

### Como funciona?

```
Dados da OS (Room) → Monta HTML com CSS → iText converte → Arquivo PDF → Compartilha
```

### Biblioteca: **iText html2pdf**

Escolhida porque permite montar o layout em **HTML/CSS** (familiar) e converter para PDF com poucas linhas de código — muito mais prático que desenhar PDF manualmente.

### Classe: `OsPdfHtmlExporter`

**Arquivo:** `app/src/main/java/.../util/OsPdfHtmlExporter.kt`

| Função | O que faz |
|--------|-----------|
| `buildHtml(ctx)` | Monta HTML do orçamento da OS (cliente, veículo, peças, serviços, total) |
| `buildGestaoHtml(ctx)` | Monta HTML do relatório gerencial |
| `convertHtmlToFile(html, file)` | Converte HTML em arquivo `.pdf` |

**Print 1 — Montagem do HTML:**

```kotlin
// OsPdfHtmlExporter.kt — linhas 84-90
fun buildHtml(ctx: OsPdfContext): String {
    val servRows = if (ctx.servicos.isEmpty()) {
        """<tr><td colspan="2" class="muted">Nenhum serviço registrado.</td></tr>"""
    } else {
        ctx.servicos.joinToString(separator = "") { r ->
            """<tr><td>${r.descricao.htmlEsc()}</td><td class="right">${r.valor.htmlEsc()}</td></tr>"""
        }
    }
    // ... monta HTML completo com CSS embutido
}
```

**Print 2 — Conversão HTML → PDF:**

```kotlin
// OsPdfHtmlExporter.kt — linhas 423-434
fun convertHtmlToFile(html: String, file: File) {
    file.parentFile?.mkdirs()
    val props = ConverterProperties()
    val fonts: FontProvider = DefaultFontProvider(true, true, false)
    props.fontProvider = fonts
    FileOutputStream(file).use { out ->
        HtmlConverter.convertToPdf(
            ByteArrayInputStream(html.toByteArray(StandardCharsets.UTF_8)),
            out,
            props,
        )
    }
}
```

### Tela que dispara: `DetalheOSActivity.compartilharResumo()`

**Arquivo:** `app/src/main/java/.../ui/os/DetalheOSActivity.kt`

```kotlin
// DetalheOSActivity.kt — linhas 255-258
val html = OsPdfHtmlExporter.buildHtml(ctx)
val outFile = File(cacheDir, "os_$osId.pdf")
outFile.delete()
OsPdfHtmlExporter.convertHtmlToFile(html, outFile)
```

### Compartilhamento: `PdfShareHelper.sharePdf()`

Tenta abrir o **WhatsApp** primeiro; se não instalado, usa o seletor do Android.

```kotlin
// PdfShareHelper.kt — linhas 27-38
val whatsapp = Intent(base).apply { setPackage("com.whatsapp") }
val whatsappBiz = Intent(base).apply { setPackage("com.whatsapp.w4b") }
val launched = when {
    whatsapp.resolveActivity(context.packageManager) != null -> {
        context.startActivity(whatsapp)
        true
    }
    whatsappBiz.resolveActivity(context.packageManager) != null -> {
        context.startActivity(whatsappBiz)
        true
    }
    else -> false
}
```

---

## Slide 6 — Relatório Gerencial e Gráficos

### Por que relatórios e gráficos?

- **Visão rápida** do financeiro da oficina
- **Tomada de decisão** — quanto está a receber, quanto já entrou
- **Comparação visual** — peças vs. mão de obra, OS abertas vs. fechadas

### Tela: `GestaoFragment`

**Arquivo:** `app/src/main/java/.../ui/gestao/GestaoFragment.kt`

#### Indicadores exibidos (KPIs)

| Indicador | Origem |
|-----------|--------|
| OS abertas (qtd + valor) | `ordemServicoDao().countOsAbertas()` |
| OS fechadas (qtd + valor) | `ordemServicoDao().countOsFechadas()` |
| A receber | OS fechadas não pagas |
| Recebidos | OS fechadas pagas |
| Peças e serviços | Somas por `PecaDao` e `ServicoDao` |

**Print — carregamento dos dados:**

```kotlin
// GestaoFragment.kt — linhas 124-137
dashboardData = GestaoDashboardData(
    qOsAbertas = db.ordemServicoDao().countOsAbertas(),
    qOsFechadas = db.ordemServicoDao().countOsFechadas(),
    vOsAbertas = db.ordemServicoDao().sumValorTotalOsAbertas(),
    vOsFechadas = db.ordemServicoDao().sumValorTotalOsFechadas(),
    aReceber = db.ordemServicoDao().sumValorAReceber(),
    recebidos = db.ordemServicoDao().sumValorRecebido(),
    pecasGeral = db.pecaDao().sumValorGeral(),
    servicosGeral = db.servicoDao().sumValorGeral(),
    // ...
)
```

### Gráficos: `GestaoChartsBinder` + **MPAndroidChart**

**Por que MPAndroidChart?** Biblioteca open-source madura, amplamente usada, com suporte nativo a pizza, barras e linha — integração simples via XML + Kotlin.

**Tipos de gráfico disponíveis:**

| Tipo | Classe Android |
|------|----------------|
| Pizza | `PieChart` |
| Barras verticais | `BarChart` |
| Barras horizontais | `HorizontalBarChart` |
| Linha | `LineChart` |

**Métricas selecionáveis:**

```kotlin
// GestaoDashboardData.kt — linhas 18-31
enum class GestaoMetrica {
    OS_QUANTIDADE,
    FINANCEIRO_VALORES,
    PECAS_SERVICOS_GERAL,
    PECAS_SERVICOS_ABERTO,
    PECAS_SERVICOS_FECHADO,
}

enum class GestaoTipoGrafico {
    PIZZA, BARRAS, BARRAS_HORIZONTAL, LINHA,
}
```

**Print — renderização do gráfico:**

```kotlin
// GestaoChartsBinder.kt — linhas 52-66
fun render(data: GestaoDashboardData, metrica: GestaoMetrica, tipo: GestaoTipoGrafico) {
    val slices = buildSlices(data, metrica)
    if (slices.isEmpty()) {
        hideAllCharts()
        emptyView.visibility = View.VISIBLE
        return
    }
    when (tipo) {
        GestaoTipoGrafico.PIZZA -> showPie(slices)
        GestaoTipoGrafico.BARRAS -> showBar(barChart, slices, metrica)
        GestaoTipoGrafico.BARRAS_HORIZONTAL -> showBar(horizontalBarChart, slices, metrica)
        GestaoTipoGrafico.LINHA -> showLine(slices, metrica)
    }
}
```

### Exportação do Relatório Gerencial em PDF

Botão **"Exportar relatório"** chama `exportarRelatorio()`:

1. Busca todas as OS abertas e fechadas
2. Monta resumo + detalhamento por OS
3. Gera PDF com `buildGestaoHtml()`
4. Compartilha via WhatsApp

```kotlin
// GestaoFragment.kt — linhas 224-227
val html = OsPdfHtmlExporter.buildGestaoHtml(pdfContext)
val outFile = File(ctx.cacheDir, "relatorio_gestao.pdf")
outFile.delete()
OsPdfHtmlExporter.convertHtmlToFile(html, outFile)
```

**Por que PDF no relatório gerencial?** Permite arquivar, enviar ao contador ou imprimir — prático para fechamento mensal.

---

## Slide 7 — IA / OCR — Leitura da Placa por Foto

### O que é?

Recurso que **fotografa a placa do veículo** e preenche automaticamente o campo "Placa" no cadastro.

### Por que usar IA (ML Kit)?

| Motivo | Explicação |
|--------|------------|
| **Agilidade** | Mecânico não digita — aponta a câmera e pronto |
| **Menos erro** | Evita digitar placa errada (troca de letras/números) |
| **Praticidade** | Funciona **offline**, no próprio aparelho |
| **Sem custo de API** | Google ML Kit é gratuito para reconhecimento de texto |

> **Nota:** Não é ChatGPT ou IA generativa. É **OCR** (Optical Character Recognition) — reconhecimento óptico de caracteres, tecnologia de visão computacional do Google.

### Biblioteca: **Google ML Kit Text Recognition**

Processa a imagem localmente, retorna o texto detectado.

### Fluxo completo

```
Botão "Ler placa (foto)" → Permissão câmera → Tira foto → ML Kit lê texto → Regex extrai placa → Preenche campo
```

### Passo 1 — Solicitar foto (`VeiculosFragment`)

```kotlin
// VeiculosFragment.kt — linhas 144-165
private fun solicitarFotoPlaca(edtPlaca: EditText) {
    placaFieldRef = edtPlaca
    when {
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED -> tirarFoto()
        else -> cameraPermission.launch(Manifest.permission.CAMERA)
    }
}

private fun tirarFoto() {
    val file = File(ctx.cacheDir, "placa_${System.currentTimeMillis()}.jpg")
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
    photoUri = uri
    takePicture.launch(uri)
}
```

### Passo 2 — Reconhecimento com ML Kit

```kotlin
// VeiculosFragment.kt — linhas 180-187
val image = InputImage.fromBitmap(bmp, 0)
TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    .process(image)
    .addOnSuccessListener { result ->
        val placa = PlacaOcrHelper.fromOcrText(result.text)
        if (placa != null) {
            edtPlaca.setText(placa)
            Toast.makeText(ctx, "Placa: $placa", Toast.LENGTH_SHORT).show()
        }
    }
```

### Passo 3 — Extrair placa do texto (`PlacaOcrHelper`)

O OCR retorna **todo o texto** da imagem. Esta função filtra e encontra o padrão de placa brasileira.

```kotlin
// PlacaOcrHelper.kt — linhas 6-22
object PlacaOcrHelper {
    private val MERCOSUL = Pattern.compile("[A-Z]{3}[0-9][A-Z][0-9]{2}")  // ABC1D23
    private val ANTIGA = Pattern.compile("[A-Z]{3}[0-9]{4}")               // ABC1234

    fun fromOcrText(raw: String): String? {
        val compact = raw.uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        MERCOSUL.matcher(compact).run { if (find()) return group() }
        ANTIGA.matcher(compact).run { if (find()) return group() }
        return null
    }
}
```

**Formatos suportados:**
- **Antigo:** `ABC1234` (3 letras + 4 números)
- **Mercosul:** `ABC1D23` (3 letras + 1 número + 1 letra + 2 números)

---

## Slide 8 — Consulta de Placa (Ke Placa)

### O que faz?

Dado uma placa válida, busca automaticamente **marca, modelo, ano e cor** do veículo e preenche o formulário.

### Por que usar consulta automática?

| Benefício | Detalhe |
|-----------|---------|
| **Rapidez** | Cadastro do veículo em segundos |
| **Precisão** | Dados vêm de base pública de veículos |
| **Experiência** | Mecânico só informa a placa |
| **Praticidade** | Sem API paga — usa site público Ke Placa |

### Como funciona tecnicamente?

```
Placa digitada → HTTP GET keplaca.com/placa/ABC1234 → Jsoup parse HTML → Extrai marca/modelo/ano/cor → Preenche campos
```

### Bibliotecas envolvidas

| Biblioteca | Papel |
|------------|-------|
| **OkHttp** | Faz a requisição HTTP com User-Agent de navegador |
| **Jsoup** | Interpreta o HTML da página e extrai os dados |
| **Conscrypt** | Garante conexão HTTPS segura |

### Classe principal: `KeplacaPlateLookupService`

**Arquivo:** `app/src/main/java/.../data/vehicle/KeplacaPlateLookupService.kt`

#### Função `lookupWithDetails(placa)` — consulta completa

```kotlin
// KeplacaPlateLookupService.kt — linhas 118-132
suspend fun lookupWithDetails(placa: String): PlateLookupOutcome = withContext(Dispatchers.IO) {
    val normalizada = placa.trim().uppercase(Locale.ROOT).replace("-", "")
    if (normalizada.isBlank() || !isPlacaFormatoBr(normalizada)) {
        return@withContext PlateLookupOutcome(null, "Informe uma placa válida...")
    }
    val url = Uri.parse(BASE).buildUpon().appendPath(normalizada).build().toString()
    val request = Request.Builder()
        .url(url)
        .header("User-Agent", chromeUa)
        .get()
        .build()
    // ... executa HTTP e parseia HTML
}
```

#### Função `parseDetailTable(doc)` — extrai dados da tabela HTML

```kotlin
// KeplacaPlateLookupService.kt — linhas 89-111
private fun parseDetailTable(doc: Document): PlateLookupResult? {
    val table = doc.selectFirst("table.fipeTablePriceDetail") ?: return null
    val map = LinkedHashMap<String, String>()
    for (row in table.select("tr")) {
        val cells = row.select("td")
        if (cells.size < 2) continue
        val key = normalizeLabel(cells[0].text())
        val value = cells[1].text().trim()
        map[key] = value
    }
    return PlateLookupResult(
        marca = map["marca"].orEmpty(),
        modelo = map["modelo"].orEmpty(),
        ano = map["ano"].orEmpty(),
        cor = map["cor"].orEmpty(),
    )
}
```

### Integração na tela (`VeiculosFragment`)

Botão **"Consultar placa"** preenche marca, modelo, ano e cor:

```kotlin
// VeiculosFragment.kt — linhas 255-271
btnApi.setOnClickListener {
    viewLifecycleOwner.lifecycleScope.launch {
        val placaNormalizada = normalizePlaca(placa.text.toString())
        placa.setText(placaNormalizada)
        val outcome = plateLookup.lookupWithDetails(placaNormalizada)
        val result = outcome.result
        if (result == null) {
            Toast.makeText(ctx, outcome.errorMessage ?: "...", Toast.LENGTH_LONG).show()
        } else {
            marca.setText(result.marca)
            modelo.setText(result.modelo)
            ano.setText(result.ano)
            cor.setText(result.cor)
        }
    }
}
```

### Resultado retornado

```kotlin
// PlateLookupService.kt — linhas 3-8
data class PlateLookupResult(
    val marca: String,
    val modelo: String,
    val ano: String,
    val cor: String
)
```

---

## Slide 9 — Resumo das Funções Importantes

| Arquivo | Função / Classe | Responsabilidade |
|---------|-----------------|------------------|
| `MainActivity.kt` | `switchTab()` | Navegação entre abas |
| `AppDatabase.kt` | `getInstance()` | Singleton do banco Room |
| `OsPdfHtmlExporter.kt` | `buildHtml()` | HTML do orçamento |
| `OsPdfHtmlExporter.kt` | `buildGestaoHtml()` | HTML do relatório gerencial |
| `OsPdfHtmlExporter.kt` | `convertHtmlToFile()` | HTML → PDF (iText) |
| `PdfShareHelper.kt` | `sharePdf()` | Compartilha PDF (WhatsApp) |
| `DetalheOSActivity.kt` | `compartilharResumo()` | Exporta orçamento da OS |
| `GestaoFragment.kt` | `carregar()` | Carrega KPIs do dashboard |
| `GestaoFragment.kt` | `exportarRelatorio()` | Exporta relatório gerencial |
| `GestaoChartsBinder.kt` | `render()` | Desenha gráficos |
| `GestaoChartsBinder.kt` | `buildSlices()` | Prepara dados para gráfico |
| `PlacaOcrHelper.kt` | `fromOcrText()` | Extrai placa do texto OCR |
| `VeiculosFragment.kt` | `reconhecerPlaca()` | ML Kit + preenche placa |
| `VeiculosFragment.kt` | botão consultar | Chama Ke Placa |
| `KeplacaPlateLookupService.kt` | `lookupWithDetails()` | Consulta placa na web |
| `KeplacaPlateLookupService.kt` | `parseDetailTable()` | Parse HTML do site |

---

## Slide 10 — Diagrama de Arquitetura

```
┌─────────────────────────────────────────────────────────┐
│                    CAMADA UI (Kotlin)                    │
│  LoginActivity │ MainActivity │ Fragments │ Activities  │
└────────────────────────┬────────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────────┐
│                  CAMADA UTIL                             │
│  OsPdfHtmlExporter │ PdfShareHelper │ PlacaOcrHelper    │
└────────────────────────┬────────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────────┐
│                  CAMADA DATA                             │
│  AppDatabase (Room) │ KeplacaPlateLookupService         │
│  DAOs │ Entities │ EmpresaConfigManager                  │
└────────────────────────┬────────────────────────────────┘
                         │
┌────────────────────────▼────────────────────────────────┐
│              BIBLIOTECAS EXTERNAS                        │
│  iText │ ML Kit │ MPAndroidChart │ OkHttp │ Jsoup       │
└─────────────────────────────────────────────────────────┘
```

---

## Slide 11 — Fluxo: Cadastro de Veículo com Placa

```
┌──────────────┐     ┌──────────────┐     ┌─────────────────┐
│ Opção A:     │     │ Opção B:     │     │ Salvar no       │
│ Foto OCR     │     │ Consultar    │     │ Room (SQLite)   │
│ (ML Kit)     │     │ Placa        │     │                 │
└──────┬───────┘     └──────┬───────┘     └────────▲────────┘
       │                    │                      │
       ▼                    ▼                      │
  PlacaOcrHelper    KeplacaPlateLookupService      │
  extrai placa      preenche marca/modelo/ano/cor  │
       │                    │                      │
       └────────┬───────────┘                      │
                ▼                                  │
         Formulário preenchido ────────────────────┘
```

---

## Slide 12 — Fluxo: Exportação PDF

```
┌─────────────┐    ┌──────────────────┐    ┌─────────────────┐
│ Usuário     │───▶│ Busca dados OS   │───▶│ buildHtml() ou  │
│ clica       │    │ no Room          │    │ buildGestaoHtml()│
│ "Exportar"  │    └──────────────────┘    └────────┬────────┘
└─────────────┘                                       │
                                                      ▼
┌─────────────┐    ┌──────────────────┐    ┌─────────────────┐
│ WhatsApp /  │◀───│ PdfShareHelper   │◀───│ convertHtmlTo   │
│ Compartilhar│    │ .sharePdf()      │    │ File() → .pdf   │
└─────────────┘    └──────────────────┘    └─────────────────┘
```

---

## Guia de Prints para os Slides

Abra os arquivos no Android Studio / Cursor e capture a tela das regiões indicadas:

| Slide | Arquivo | Linhas sugeridas | O que mostrar |
|-------|---------|------------------|---------------|
| 2 | `MainActivity.kt` | 77–83 | `createFragment()` |
| 3 | `app/build.gradle.kts` | 53–84 | Bloco `dependencies` |
| 4 | `AppDatabase.kt` | 22–41 e 57–67 | Entities + getInstance |
| 5 | `OsPdfHtmlExporter.kt` | 423–434 | convertHtmlToFile |
| 5 | `DetalheOSActivity.kt` | 204–280 | compartilharResumo |
| 5 | `PdfShareHelper.kt` | 13–47 | sharePdf |
| 6 | `GestaoFragment.kt` | 120–166 | carregar KPIs |
| 6 | `GestaoChartsBinder.kt` | 52–92 | render + buildSlices |
| 6 | `GestaoFragment.kt` | 169–246 | exportarRelatorio |
| 7 | `VeiculosFragment.kt` | 167–199 | reconhecerPlaca |
| 7 | `PlacaOcrHelper.kt` | 6–22 | fromOcrText |
| 8 | `KeplacaPlateLookupService.kt` | 118–178 | lookupWithDetails |
| 8 | `VeiculosFragment.kt` | 255–271 | btnApi onClick |

---

## Conclusão (Slide Final)

O **Sistema Mec** é um app Android completo para oficinas mecânicas, desenvolvido em **Kotlin**, com foco em **praticidade**:

- **Room** — dados locais, sem internet
- **ML Kit** — leitura de placa por foto (IA/OCR)
- **Ke Placa + Jsoup** — consulta automática de veículo
- **MPAndroidChart** — gráficos gerenciais interativos
- **iText html2pdf** — PDFs profissionais compartilháveis via WhatsApp

Todas as tecnologias foram escolhidas por serem **maduras, gratuitas ou acessíveis, e fáceis de integrar** no ecossistema Android.
