FROM node:20-alpine
WORKDIR /app
COPY package*.json ./
RUN npm install --omit=dev
COPY index.js ./
RUN mkdir -p /app/data && chown -R node:node /app
USER node
ENV NODE_ENV=production
ENV PORT=8090
ENV DATA_DIR=/app/data
EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=5s --start-period=5s CMD sh -c 'wget -qO- "http://127.0.0.1:${PORT:-8090}/health" || exit 1'
CMD ["node", "index.js"]
