# Etapa 1: dependencias
FROM node:24-slim AS dependencias
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci

# Etapa 2: compilar. rewrites() y la CSP se fijan ACA, al compilar.
FROM node:24-slim AS compilacion
WORKDIR /app
ARG API_INTERNAL_URL=http://backend:8080
ARG IMG_HOST=https://yqenlzqhnsnpdzguzrue.supabase.co
ENV API_INTERNAL_URL=$API_INTERNAL_URL \
    IMG_HOST=$IMG_HOST \
    NEXT_OUTPUT=standalone \
    NEXT_TELEMETRY_DISABLED=1
COPY --from=dependencias /app/node_modules ./node_modules
COPY . .
RUN npm run build
RUN test -f .next/standalone/server.js

# Etapa 3: imagen final, solo lo necesario para ejecutar
FROM node:24-slim AS final
WORKDIR /app
ENV NODE_ENV=production \
    NEXT_TELEMETRY_DISABLED=1 \
    PORT=3000 \
    HOSTNAME=0.0.0.0
COPY --from=compilacion --chown=node:node /app/.next/standalone ./
COPY --from=compilacion --chown=node:node /app/.next/static ./.next/static
COPY --from=compilacion --chown=node:node /app/public ./public
USER node
EXPOSE 3000
CMD ["node", "server.js"]
