# Hugging Face Space for the CodeLab demo.
# It downloads the newest code from GitHub each time the Space is (re)built, so this file never
# needs to change: push to GitHub, then press "Factory rebuild" in the Space's settings.

FROM eclipse-temurin:21-jdk AS build
# ADD re-downloads the archive on every build, so a new commit always produces a new image.
ADD https://github.com/badejotravis777/codelab/archive/refs/heads/main.tar.gz /tmp/codelab.tar.gz
RUN mkdir /src && tar -xzf /tmp/codelab.tar.gz -C /src --strip-components=1
WORKDIR /src
RUN chmod +x mvnw && ./mvnw -q -B package -DskipTests

# A JDK, not a JRE: CodeLab compiles students' code with the JDK's built-in compiler.
FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY --from=build /src/target/codelab.jar /app/codelab.jar
# Demo data, Hugging Face's port, and settings for running behind its HTTPS proxy
# (Spaces are always served over HTTPS, so the login cookie is marked Secure).
ENV SPRING_PROFILES_ACTIVE=demo \
    SERVER_PORT=7860 \
    SERVER_FORWARD_HEADERS_STRATEGY=framework \
    SERVER_TOMCAT_USE_RELATIVE_REDIRECTS=true \
    SERVER_SERVLET_SESSION_COOKIE_SECURE=true
EXPOSE 7860
CMD ["java", "-Xmx2g", "-jar", "/app/codelab.jar"]
