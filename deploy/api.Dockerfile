# Imagem da API (modulo `api`). Contexto de build: a raiz do projeto.
# As imagens base sao multi-arquitetura, entao funcionam na VM ARM da Oracle.

# ---- 1. Compilacao --------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
# -DskipTests (e nao -Dmaven.test.skip): os testes precisam de MariaDB, mas os
# test-jar de `aplicacao` e `infraestrutura` ainda precisam ser gerados.
# copy-dependencies junta as bibliotecas de execucao em api/target/dependency.
RUN mvn -B -q -pl api -am -DskipTests package \
        dependency:copy-dependencies -DincludeScope=runtime

# ---- 2. Execucao ----------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/api/target/dependency/ lib/
COPY --from=build /src/api/target/api-*.jar lib/
RUN useradd --system --no-create-home eventos
USER eventos
EXPOSE 7070
ENTRYPOINT ["java", "-cp", "/app/lib/*", "br.ueg.eventos.api.Servidor"]
