# Build multi-etapa. El contexto de build es la RAÍZ del repo (el POM padre y los módulos hermanos lo necesitan):
#   docker build -f services/user-profiles/Dockerfile -t urbanmove/user-profiles .
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
COPY pom.xml checkstyle.xml ./
COPY .mvn .mvn
COPY libs libs
COPY lambdas lambdas
COPY services services
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl services/user-profiles -am package -DskipTests -Dcheckstyle.skip=true

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app
# curl para el healthcheck; usuario sin privilegios
RUN apk add --no-cache curl && addgroup -S urbanmove && adduser -S urbanmove -G urbanmove
USER urbanmove
COPY --from=builder /build/services/user-profiles/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
