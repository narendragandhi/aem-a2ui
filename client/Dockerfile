# Client Dockerfile - Multi-stage build
FROM node:22-alpine AS builder

WORKDIR /app

# Copy package files
COPY package.json package-lock.json ./
COPY client/package.json ./client/

# Install dependencies
RUN npm ci

# Copy source
COPY client/ ./client/
WORKDIR /app/client

# Build for production
RUN npm run build:app

# Production stage with nginx
FROM nginx:alpine

# Copy built assets
COPY --from=builder /app/client/dist-app /usr/share/nginx/html

# Copy nginx configuration
COPY client/nginx.conf /etc/nginx/conf.d/default.conf

# Expose port
EXPOSE 80

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=5s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:80/ || exit 1

CMD ["nginx", "-g", "daemon off;"]
