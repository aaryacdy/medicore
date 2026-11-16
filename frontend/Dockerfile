# syntax=docker/dockerfile:1
# ---------------------------------------------------------------------
# MediCore frontend – multi-stage build
#   Stage 1: compile the Angular app with Node
#   Stage 2: serve the static files with nginx, which also proxies /api to the backend
# ---------------------------------------------------------------------
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build:prod

FROM nginx:1.29-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/frontend/browser /usr/share/nginx/html
EXPOSE 80
HEALTHCHECK --interval=15s --timeout=3s --retries=3 CMD wget -q --spider http://127.0.0.1/ || exit 1
