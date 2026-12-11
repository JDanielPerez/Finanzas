# syntax=docker/dockerfile:1

# ---- Compilación ----
FROM node:22-alpine AS build
WORKDIR /fuente
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# ---- Servidor ----
# nginx sirve la PWA y reenvía /api al backend (mismo origen, sin CORS).
FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /fuente/dist /usr/share/nginx/html
EXPOSE 80
