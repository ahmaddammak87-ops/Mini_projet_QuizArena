# ---------- Etape 1 : compilation avec Maven ----------
FROM maven:3.8.8-eclipse-temurin-11 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests dependency:copy-dependencies -DoutputDirectory=target/lib

# ---------- Etape 2 : image d'execution ----------
FROM eclipse-temurin:11-jre
WORKDIR /app
COPY --from=build /build/target/quizarena-1.0.jar app.jar
COPY --from=build /build/target/lib lib/
COPY docker-entrypoint.sh .
RUN chmod +x docker-entrypoint.sh

# 1099/1100 : RMI   5000 : TCP du jeu (SSL)   61616 : broker JMS   9999/udp : compte a rebours et sondes
EXPOSE 1099 1100 5000 61616 9999/udp
ENTRYPOINT ["./docker-entrypoint.sh"]
