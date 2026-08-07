# Sistema Mec — backend (API + web + banco SQL).
# Imagem pronta para Railway, Render ou qualquer host com Docker.
FROM node:20-alpine

# 'curl' é usado como fallback na consulta de placa (contorna o Cloudflare).
RUN apk add --no-cache curl

WORKDIR /app/server

# Instala só dependências de produção (cache eficiente).
COPY package*.json ./
RUN npm install --omit=dev --no-audit --no-fund

# Copia o restante do código do servidor.
COPY . .

# Pasta das fotos do checklist. Em produção, monte um volume aqui para persistir.
RUN mkdir -p uploads/checklist

ENV NODE_ENV=production
# A plataforma injeta a porta em PORT; o app já respeita process.env.PORT.
EXPOSE 3000

CMD ["node", "src/index.js"]
