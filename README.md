# Sistema Mecânico

Aplicativo Android profissional para gestão de oficinas mecânicas: clientes, veículos, ordens de serviço, financeiro e relatórios em PDF.

## Funcionalidades

- Cadastro de **clientes**, **veículos** e **ordens de serviço**
- Lançamento de **peças** e **serviços** por OS
- Controle de **pagamento recebido** e valores a receber
- **Gestão** com resumo financeiro e **gráficos** (pizza, barras, linha)
- Exportação de **orçamento em PDF** e compartilhamento
- Consulta de **placa** (Ke Placa) e leitura por **câmera/OCR**
- Configuração da **empresa** (logo, dados no PDF) e API de placa
- Interface em **português brasileiro**, tema claro/escuro

## Requisitos

- Android Studio (Giraffe ou superior recomendado)
- JDK 17
- Dispositivo ou emulador **Android 7.0+** (API 24)

## Como executar

1. Abra a pasta do projeto no Android Studio.
2. Aguarde o sync do Gradle.
3. Conecte um dispositivo ou inicie um emulador.
4. Run ▶ no módulo `app`.

## Estrutura principal

| Pacote | Responsabilidade |
|--------|------------------|
| `ui.clientes` / `veiculos` / `os` | Telas de cadastro e listagem |
| `ui.gestao` | Dashboard, gráficos e indicadores |
| `ui.config` | Dados da empresa e API |
| `data.db` | Banco Room (SQLite local) |
| `util` | PDF, validações, locale, formatação |

## Backup

Consulte [BACKUP.md](BACKUP.md) para localização do arquivo ZIP de segurança.

## Licença de uso

Projeto Voltado para o curso Academico de Analise Desenvolvimento de Sistemas - PDM
Professor : Rodrigo.
