# Build the SPA with Vite, serve the static bundle with non-root nginx (nginx-unprivileged) on port 3000.
FROM node:26-alpine AS build
WORKDIR /app
# package-lock.json is not versioned (.gitignore) and excluded via .dockerignore: versions resolve at build time,
# exactly as in a fresh checkout.
COPY package.json ./
RUN npm install --no-audit --no-fund
ARG VITE_API_URL=http://localhost:8080
ENV VITE_API_URL=$VITE_API_URL
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.31-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 3000
