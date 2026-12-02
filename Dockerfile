# ============================================================
#  AulaLógica Web — imagen para publicarla en internet (Render)
#  1) Compila el código Java   2) Lo ejecuta con un Java liviano
# ============================================================

# ---------- Etapa 1: compilar ----------
FROM eclipse-temurin:21-jdk AS compilar
WORKDIR /app
COPY src ./src
RUN javac -encoding UTF-8 -d out -sourcepath src src/ec/edu/uta/aulalogica/Main.java

# ---------- Etapa 2: ejecutar ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=compilar /app/out ./out
COPY web ./web
COPY contenido ./contenido
COPY lib ./lib

# No se ejecuta como administrador (root), por seguridad
RUN useradd --uid 10001 --no-create-home --shell /usr/sbin/nologin aula && chown -R aula /app
USER aula

# Render indica el puerto en la variable PORT (por defecto 10000)
ENV PORT=10000
EXPOSE 10000

# lib/* contiene el driver de PostgreSQL. La memoria se limita para el plan gratis (512 MB).
CMD ["java", "-XX:MaxRAMPercentage=70", "-cp", "out:lib/*", "ec.edu.uta.aulalogica.Main", "--sin-navegador"]
