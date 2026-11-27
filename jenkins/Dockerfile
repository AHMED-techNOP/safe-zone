FROM jenkins/jenkins:lts-jdk21

USER root

# Install prerequisites, Docker CLI, curl, git, maven, chromium
RUN apt-get update && apt-get install -y --no-install-recommends \
    apt-transport-https \
    ca-certificates \
    curl \
    gnupg \
    lsb-release \
    maven \
    git \
    procps \
    wget \
    chromium \
    && rm -rf /var/lib/apt/lists/*

# Set Chrome binary for headless Karma tests
ENV CHROME_BIN=/usr/bin/chromium

# Install Node.js 20.x and npm
RUN curl -fsSL https://deb.nodesource.com/setup_20.x | bash - \
    && apt-get install -y nodejs \
    && npm install -g @angular/cli@17 \
    && rm -rf /var/lib/apt/lists/*

# Install Docker CLI & Docker Compose plugin
RUN install -m 0755 -d /etc/apt/keyrings \
    && curl -fsSL https://download.docker.com/linux/debian/gpg -o /etc/apt/keyrings/docker.asc \
    && chmod a+r /etc/apt/keyrings/docker.asc \
    && echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/debian $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | tee /etc/apt/sources.list.d/docker.list > /dev/null \
    && apt-get update \
    && apt-get install -y docker-ce-cli docker-compose-plugin \
    && ln -s /usr/libexec/docker/cli-plugins/docker-compose /usr/local/bin/docker-compose 2>/dev/null || true \
    && rm -rf /var/lib/apt/lists/*

# Add jenkins user to sudoers and grant permissions
RUN usermod -aG sudo jenkins || true

# Pre-install all required Jenkins plugins at build time
COPY plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

USER jenkins

EXPOSE 8080 50000
