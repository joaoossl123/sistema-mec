# Deploy do Sistema Mec (servidor + web)

O back-end é um servidor Node/Express que serve a API **e** o app web, e precisa
de um **MySQL** e de um **disco persistente** (para as fotos do checklist).

> Resumo: **Railway** é a opção mais simples (tem MySQL + volume no mesmo lugar).
> **Render** funciona, mas o MySQL tem que ser externo.

---

## Opção A — Railway (recomendada)

1. Suba o projeto para o **GitHub** (se ainda não estiver).
2. No [railway.app](https://railway.app): **New Project → Deploy from GitHub repo** e selecione o repositório.
3. Nas **Settings** do serviço, defina **Root Directory = `server`**
   (o `Dockerfile` e o `railway.json` já estão lá — o build é automático).
4. No projeto, clique em **New → Database → Add MySQL**.
5. No serviço do app, vá em **Variables** e adicione as variáveis do MySQL usando
   *reference* (botão "Add Reference") do banco:
   - `MYSQLHOST`, `MYSQLPORT`, `MYSQLUSER`, `MYSQLPASSWORD`, `MYSQLDATABASE`
   > O `config.js` já entende essas variáveis do Railway automaticamente.
   > (Alternativa: crie `DATABASE_URL` com o valor de `MYSQL_URL`.)
6. Adicione também:
   - `JWT_SECRET` = (uma frase longa e aleatória)
   - `ADMIN_EMAIL` = `admin@oficina.com` e `ADMIN_SENHA` = (sua senha)
   - `PUBLIC_BASE_URL` = a URL pública do serviço (ex.: `https://sistema-mec.up.railway.app`)
     — usada nos links de aprovação/checklist enviados aos clientes.
7. Em **Settings → Networking**, clique em **Generate Domain** (gera a URL pública).
8. Para as **fotos do checklist** não sumirem: **New → Volume**, monte em
   `/app/server/uploads`.

Pronto. Acesse a URL pública: o login web abre em `/login.html` e a API em `/api`.
No **Android**, coloque essa URL (https) no campo **Servidor**.

---

## Opção B — Render

1. No [render.com](https://render.com): **New → Blueprint** e aponte para este repositório
   (o arquivo `render.yaml` na raiz já configura o serviço Docker + disco de uploads).
2. O Render **não** tem MySQL gerenciado — crie um MySQL externo (ex.: um MySQL no
   Railway, Aiven, Clever Cloud) e preencha as variáveis `DB_HOST`, `DB_PORT`,
   `DB_USER`, `DB_PASSWORD`, `DB_NAME` no serviço.
3. Defina `PUBLIC_BASE_URL` com a URL pública do Render.

---

## Variáveis de ambiente (referência)

| Variável | Para quê |
|---|---|
| `PORT` | Porta (a plataforma injeta automaticamente) |
| `DB_HOST` / `DB_PORT` / `DB_USER` / `DB_PASSWORD` / `DB_NAME` | Conexão MySQL |
| `MYSQLHOST` / `MYSQLPORT` / ... | Alternativa automática do Railway |
| `DATABASE_URL` ou `MYSQL_URL` | Alternativa via string `mysql://user:pass@host:port/db` |
| `JWT_SECRET` | Segredo dos tokens de login (troque em produção!) |
| `ADMIN_EMAIL` / `ADMIN_SENHA` | Usuário administrador criado no 1º boot |
| `PUBLIC_BASE_URL` | Base dos links públicos (aprovação/checklist) |
| `GOOGLE_CLIENT_ID` | (Opcional) ativa o login com Google — só com HTTPS |

---

## Teste rápido sem hospedar (túnel)

Para testar no celular sem subir para nuvem, rode o servidor localmente e exponha
com um túnel (Cloudflare):

```
tools\cloudflared.exe tunnel --url http://localhost:3000
```

Ele gera uma URL `https://xxx.trycloudflare.com` — cole no app Android (campo Servidor)
ou abra no navegador. A URL muda a cada vez que o túnel é reiniciado.
