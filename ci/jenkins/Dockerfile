
FROM node:24-bookworm-slim AS node

FROM jenkins/jenkins:lts-jdk21

USER root

# Node.js and npm
COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY --from=node /usr/local/lib/node_modules /usr/local/lib/node_modules

# Docker CLI, Docker Compose, Python and Ansible
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
    ca-certificates \
    curl \
    gnupg \
    openssh-client \
    python3 \
    python3-venv \
    && install -m 0755 -d /etc/apt/keyrings \
    && curl -fsSL https://download.docker.com/linux/debian/gpg \
    -o /etc/apt/keyrings/docker.asc \
    && chmod a+r /etc/apt/keyrings/docker.asc \
    && echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/debian $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
    > /etc/apt/sources.list.d/docker.list \
    && apt-get update \
    && apt-get install -y --no-install-recommends \
    docker-ce-cli \
    docker-compose-plugin \
    && python3 -m venv /opt/ansible \
    && /opt/ansible/bin/pip install --no-cache-dir ansible-core \
    && /opt/ansible/bin/ansible-galaxy collection install community.docker \
    -p /opt/ansible/collections \
    && ln -sf /usr/local/lib/node_modules/npm/bin/npm-cli.js /usr/local/bin/npm \
    && ln -sf /usr/local/lib/node_modules/npm/bin/npx-cli.js /usr/local/bin/npx \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

ENV PATH="/opt/ansible/bin:${PATH}"
ENV ANSIBLE_COLLECTIONS_PATH="/opt/ansible/collections"

RUN for cmd in ansible ansible-config ansible-console ansible-doc ansible-galaxy ansible-inventory ansible-playbook ansible-pull ansible-vault; do \
    ln -sf "/opt/ansible/bin/$cmd" "/usr/local/bin/$cmd"; \
    done

RUN node --version \
    && npm --version \
    && docker --version \
    && docker compose version \
    && ansible --version

RUN install -d -o jenkins -g jenkins /home/jenkins/workspaces \
    /var/jenkins_home/travel-plan-releases

USER jenkins
