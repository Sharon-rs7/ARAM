# Multi-Stage Build for React SPA
FROM node:20-alpine AS build
WORKDIR /app

COPY package*.json ./
RUN npm install

COPY . .
ARG VITE_API_BASE_URL=/api
ARG VITE_AUTH_SERVICE_BASE_URL=/api
ARG VITE_AI_SERVICE_BASE_URL=/ai-api
ARG VITE_USE_MOCKS=false
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL
ENV VITE_AUTH_SERVICE_BASE_URL=$VITE_AUTH_SERVICE_BASE_URL
ENV VITE_AI_SERVICE_BASE_URL=$VITE_AI_SERVICE_BASE_URL
ENV VITE_USE_MOCKS=$VITE_USE_MOCKS
RUN npm run build

# Production Nginx Server
FROM nginx:1.25-alpine
WORKDIR /usr/share/nginx/html
RUN rm -rf ./*
COPY --from=build /app/dist .
COPY nginx.conf /etc/nginx/conf.d/default.conf

EXPOSE 80

CMD ["nginx", "-g", "daemon off;"]
