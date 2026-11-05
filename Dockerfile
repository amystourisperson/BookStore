FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build
COPY bookstore-backend/bookish/pom.xml ./pom.xml
RUN mvn -B dependency:go-offline
COPY bookstore-backend/bookish/src ./src
RUN mvn -B -DskipTests package

FROM node:22-bookworm-slim AS frontend
WORKDIR /build
ENV NEXT_TELEMETRY_DISABLED=1
ENV NEXT_PUBLIC_API_URL=/api
COPY bookstore-frontend/package.json bookstore-frontend/package-lock.json ./
RUN npm ci --legacy-peer-deps
COPY bookstore-frontend/ ./
RUN npm run build -- --webpack

FROM eclipse-temurin:21-jre-jammy AS java-runtime
FROM node:22-bookworm-slim
WORKDIR /app
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 HOSTNAME=0.0.0.0
ENV JAVA_HOME=/opt/java/openjdk
ENV PATH="/opt/java/openjdk/bin:${PATH}"
COPY --from=java-runtime /opt/java/openjdk /opt/java/openjdk
COPY --from=backend /build/target/bookstore-0.0.1-SNAPSHOT.jar ./backend.jar
COPY --from=frontend /build/.next/standalone ./
COPY --from=frontend /build/.next/static ./.next/static
COPY --from=frontend /build/public ./public
COPY deploy ./deploy
EXPOSE 3000
CMD ["node", "deploy/start.mjs"]
