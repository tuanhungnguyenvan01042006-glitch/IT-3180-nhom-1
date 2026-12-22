FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS build

WORKDIR /build

# Keep the project's Maven version and cache dependencies before copying source.
COPY pom.xml mvnw ./
COPY .mvn/ .mvn/
RUN chmod 0755 mvnw \
    && ./mvnw --batch-mode --no-transfer-progress dependency:go-offline

COPY src/ src/

# Packaging does not run integration tests or connect to the existing database.
# Check the exact executable artifact and reject the local demo bootstrap class.
RUN ./mvnw --batch-mode --no-transfer-progress -DskipTests package \
    && jar --list --file target/bluemoon-0.0.1-SNAPSHOT.jar > /tmp/jar-contents.txt \
    && grep -Fxq 'BOOT-INF/classes/vn/bluemoon/BluemoonApplication.class' /tmp/jar-contents.txt \
    && grep -Fxq 'org/springframework/boot/loader/launch/JarLauncher.class' /tmp/jar-contents.txt \
    && jar --extract --file target/bluemoon-0.0.1-SNAPSHOT.jar META-INF/MANIFEST.MF \
    && tr -d '\r' < META-INF/MANIFEST.MF > /tmp/jar-manifest.txt \
    && grep -Fxq 'Main-Class: org.springframework.boot.loader.launch.JarLauncher' /tmp/jar-manifest.txt \
    && grep -Fxq 'Start-Class: vn.bluemoon.BluemoonApplication' /tmp/jar-manifest.txt \
    && ! grep -q 'BOOT-INF/classes/vn/bluemoon/account/LocalDemoAccounts' /tmp/jar-contents.txt

FROM eclipse-temurin:25.0.5.1_2-jre-noble AS runtime

# Apache POI autoSizeColumn needs usable fonts even in headless mode.
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 bluemoon \
    && useradd --system --uid 10001 --gid bluemoon --no-create-home \
        --home-dir /app --shell /usr/sbin/nologin bluemoon \
    && install -d -o bluemoon -g bluemoon /app

WORKDIR /app

COPY --from=build --chown=bluemoon:bluemoon /build/target/bluemoon-0.0.1-SNAPSHOT.jar app.jar

USER 10001:10001

EXPOSE 8080

ENTRYPOINT ["java", "-Djava.awt.headless=true", "-jar", "/app/app.jar"]
