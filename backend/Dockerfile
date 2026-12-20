# Imagen de produccion del backend. Se construye en dos pasos: Maven compila
# el jar con un JDK y la imagen final solo lleva el JRE y el jar.
#
# Las pruebas no corren aqui: necesitan Docker (Testcontainers) y ya las
# corre la integracion continua en cada PR.

FROM eclipse-temurin:21-jdk-alpine AS construccion
WORKDIR /fuente
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package && cp target/*.jar /caminando.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S caminando && adduser -S -G caminando caminando \
    && mkdir -p /var/lib/caminando/documentos && chown -R caminando:caminando /var/lib/caminando
COPY --from=construccion /caminando.jar /app/caminando.jar
USER caminando
# La memoria la fija el limite del contenedor; el heap toma una parte y deja
# margen para el resto de la JVM.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/caminando.jar"]
