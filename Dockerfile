
# Etapa 1: compilar a aplicação
FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

# Copia o Maven e baixa as dependências
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Copia o código-fonte e gera o JAR
COPY src ./src
RUN mvn -B -DskipTests package


# Etapa 2: executar a aplicação
FROM eclipse-temurin:21-jre

WORKDIR /app

# Copia apenas o JAR gerado
COPY --from=build /app/target/CadastroDeNinjas-0.0.1-SNAPSHOT.jar app.jar

# Executa a aplicação com um usuário não privilegiado
USER 10001

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
