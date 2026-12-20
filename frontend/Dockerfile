# Imagen de produccion del frontend: Vite compila la aplicacion y Caddy la
# sirve, con HTTPS automatico y la API detras en la misma direccion.
#
# VITE_API_URL vacio hace que el navegador llame a /api en el mismo dominio:
# sin CORS y sin una segunda direccion que mantener.

FROM node:22-alpine AS construccion
WORKDIR /fuente
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
ENV VITE_API_URL=""
RUN npm run build

FROM caddy:2-alpine
COPY --from=construccion /fuente/dist /srv
