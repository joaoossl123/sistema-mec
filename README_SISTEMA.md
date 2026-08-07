# Sistema Mec — Android + Web + App Local, integrados por um banco SQL

Sistema de gestão de oficina mecânica com **3 formas de uso** compartilhando o
**mesmo banco de dados SQL (MySQL)**:

| Forma | O que é | Pasta |
|-------|---------|-------|
| **Android** | App nativo Kotlin (já existente, agora integrado ao servidor) | `app/` |
| **Web** | Interface no navegador (celular ou PC) servida pelo backend | `server/public/` |
| **App Local** | Programa desktop (Windows) que sobe o servidor e abre a interface | `desktop/` |
| **Backend + Banco** | API REST (Node/Express) + MySQL — o "cérebro" que integra tudo | `server/` |

```
     Android (Kotlin)        Web (navegador)        App Local (Electron)
           │                       │                        │
           └──────────── REST API (HTTP/JSON) ──────────────┘
                                 │
                        Backend Node/Express
                                 │
                            Banco SQL (MySQL)
```

## Novidades desta versão

1. **Banco SQL centralizado (MySQL)** — os 3 clientes leem e gravam no mesmo banco.
2. **Checklist / Vistoria** do veículo na **ENTRADA** e na **SAÍDA** da oficina
   (quilometragem, combustível, itens OK/Avaria/N.A., observações).
3. **Aprovação do orçamento pelo cliente** — gera um **link público** que o
   cliente abre no celular e **aprova ou recusa** antes do serviço ser executado.
4. **App Web** completo e **App Local** desktop.

---

## Pré-requisitos

- **Node.js 18+** (testado com v22) — para o servidor, web e desktop.
- **MySQL** ou **MariaDB** rodando (ex.: MySQL Installer, XAMPP, WAMP...).
- **Android Studio** (só para gerar/rodar o app Android).

---

## 1) Backend + Banco (obrigatório — é o que integra tudo)

```bash
cd server
npm install
copy .env.example .env      # no PowerShell:  Copy-Item .env.example .env
```

Edite `server/.env` e ajuste o acesso ao MySQL:

```env
DB_HOST=localhost
DB_PORT=3306
DB_USER=root
DB_PASSWORD=SUA_SENHA_DO_MYSQL
DB_NAME=sistema_mec
```

Inicie o servidor:

```bash
npm start
```

Na **primeira execução** o servidor:
- cria o banco `sistema_mec` (se não existir);
- cria todas as tabelas (`schema.sql`);
- cria o usuário admin padrão do `.env` (`admin@oficina.com` / `123456`).

Você verá algo como:

```
 Web/Local:  http://localhost:3000
 API:        http://localhost:3000/api
```

## 2) App Web

Com o servidor rodando, abra no navegador:

```
http://localhost:3000
```

Entre com `admin@oficina.com` / `123456` (ou crie uma conta).
Para acessar de **outro dispositivo na mesma rede** (ex.: celular), use o IP do PC:
`http://IP_DO_PC:3000` (ex.: `http://192.168.0.10:3000`).

## 3) App Local (desktop)

```bash
cd desktop
npm install
npm start
```

O programa sobe o servidor automaticamente (se ainda não estiver rodando) e abre
a interface como um aplicativo de janela. Para gerar um instalador `.exe`:

```bash
npm run dist
```

## 4) App Android

1. Abra a pasta do projeto no **Android Studio** e rode no emulador ou celular.
2. No app, abra a aba **Servidor**:
   - **Endereço do servidor**:
     - Emulador Android → `http://10.0.2.2:3000`
     - Celular físico (mesma rede) → `http://IP_DO_PC:3000`
   - Toque **Testar** (deve mostrar "conectado ✔").
   - Faça **login** (mesmo usuário da web) ou **crie conta**.
3. Toque **Enviar meus dados para o servidor** para sincronizar o que já existe
   no aparelho com o banco central (aparecerá na Web e no App Local).

### Checklist / Vistoria (Android)
Abra uma **OS → Detalhe**, e use **Vistoria de entrada** / **Vistoria de saída**.
A vistoria é salva localmente e, se você estiver logado no servidor, também é
enviada ao banco central.

### Aprovação do cliente (Android)
No detalhe da OS, toque **Enviar para aprovação do cliente**. O app publica a OS
no servidor, gera o link e abre o **WhatsApp** com a mensagem pronta. O cliente
abre o link, vê o orçamento e **aprova/recusa**. O status volta a aparecer na Web.

---

## Fluxo de aprovação (resumo)

1. Oficina monta a OS (serviços + peças) na Web, no App Local ou no Android.
2. Clica em **Gerar link de aprovação** (web/desktop) ou **Enviar para aprovação** (Android).
3. Cliente recebe o link (WhatsApp), abre em `.../aprovar.html?token=...`, vê o
   orçamento e clica **Aprovar** ou **Recusar**.
4. A OS muda de status automaticamente (`APROVADA` / `REPROVADA`) para todos os clientes.

---

## Estrutura do banco (novas tabelas)

- `vistoria` — cabeçalho da vistoria (os_id, veiculo_id, tipo ENTRADA/SAIDA, km, combustível, responsável).
- `vistoria_item` — itens do checklist (item, estado OK/AVARIA/NAO_APLICA, observação).
- `ordem_servico` ganhou: `aprovacao_token`, `aprovacao_status`, `aprovacao_data`, `aprovacao_obs`.

---

## Portas e rede

- Servidor: **3000** (mude em `server/.env` → `PORT`).
- Para os clientes acessarem pela rede, libere a porta no firewall do Windows e
  use o IP da máquina (comando `ipconfig`).
