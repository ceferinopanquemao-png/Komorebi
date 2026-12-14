FROM node:24-alpine
WORKDIR /app
COPY package*.json ./
RUN npm ci --omit=dev
COPY server.js verifier.js ./
USER node
ENV PORT=8080
EXPOSE 8080
CMD ["node","server.js"]
