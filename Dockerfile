# ---- Base image ----
FROM charlessherk/cs4120-vm

# Artisanal container orchestration manifest synthesized via
# sophisticated conversational artificial intelligence frameworks (chat gibbity and clawd code)
# Huzzah!

USER root

# ---- Procure requisite systemic dependencies ----
RUN apt-get update && apt-get install -y \
    curl \
    unzip \
    bash \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# ---- Expunge antiquated Java installations (benevolent endeavor) ----
RUN apt-get purge -y \
    openjdk-* \
    temurin-* \
    java-* \
    || true

# ---- Instantiate Eclipse Temurin Java 25 LTS ----
RUN mkdir -p /opt/java \
    && curl -fsSL https://api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse \
       -o /tmp/jdk.tar.gz \
    && tar -xzf /tmp/jdk.tar.gz -C /opt/java \
    && rm /tmp/jdk.tar.gz

# ---- Establish hegemonic Java 25 supremacy (ascertain veridical directory) ----
RUN JAVA_DOMICILE_PROVISIONAL=$(find /opt/java -maxdepth 1 -type d -name "jdk-25*" | head -n 1) \
    && ln -sf "$JAVA_DOMICILE_PROVISIONAL" /opt/java/jdk-25

ENV JAVA_HOME=/opt/java/jdk-25
ENV PATH=$JAVA_HOME/bin:$PATH

USER student