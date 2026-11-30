# CodeLab as a container image, for hosts such as Hugging Face Spaces, Render or Railway, or a
# school server with Docker.
#
#   docker build -t codelab .
#   docker run -p 8080:8080 -e CODELAB_ADMIN_PASSWORD=choose-one codelab
#
# Add  -e SPRING_PROFILES_ACTIVE=demo  to start with the example class instead of an empty site.
# Without the demo profile, data is kept in /app/data: mount a volume there to keep it.

# ---- Stage 1: build the jar -------------------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
# Copy the build files first, so the slow library download is cached until pom.xml changes.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

# ---- Stage 2: run it --------------------------------------------------------------------------
# A JDK, not a JRE: CodeLab compiles students' code with the JDK's built-in compiler.
FROM eclipse-temurin:21-jdk
RUN useradd --create-home --shell /usr/sbin/nologin codelab \
    && mkdir -p /app/data \
    && chown -R codelab:codelab /app \
    && chmod 777 /app/data
WORKDIR /app
COPY --from=build /src/target/codelab.jar /app/codelab.jar
USER codelab
# Hosts put CodeLab behind an HTTPS proxy: trust its X-Forwarded-* headers and use relative
# redirects, so links and log-in redirects stay on https.
ENV JAVA_OPTS="-Xmx1g" \
    SERVER_PORT=8080 \
    SERVER_FORWARD_HEADERS_STRATEGY=framework \
    SERVER_TOMCAT_USE_RELATIVE_REDIRECTS=true
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/codelab.jar"]
