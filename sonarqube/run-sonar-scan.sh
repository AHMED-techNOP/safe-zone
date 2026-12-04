#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${ROOT_DIR}/sonarqube/.env"

if [ -f "${ENV_FILE}" ]; then
  set -a
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
  set +a
fi

SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SONAR_TOKEN="${SONAR_TOKEN:?SONAR_TOKEN is required (run sonarqube/configure-sonarqube.sh or export SONAR_TOKEN)}"
SKIP_LOCAL_TESTS="${SKIP_LOCAL_TESTS:-false}"

if [ "${SKIP_LOCAL_TESTS}" != "true" ]; then
  echo "==> Running backend tests & JaCoCo coverage across all microservices..."
  docker run --rm \
    -v "${ROOT_DIR}/backend:/workspace" \
    -v "${HOME}/.m2:/root/.m2" \
    -w /workspace \
    maven:3.9.9-eclipse-temurin-21 \
    mvn test

  echo "==> Running frontend tests & LCOV coverage..."
  if [ -d "${ROOT_DIR}/frontend/node_modules" ]; then
    (cd "${ROOT_DIR}/frontend" && npm run test:ci)
  else
    echo "WARNING: frontend/node_modules missing; skipping local Karma run."
  fi
fi

# Resolve localhost for Dockerized sonar-scanner-cli
SCANNER_SONAR_URL="${SONAR_HOST_URL}"
SCANNER_SONAR_URL="${SCANNER_SONAR_URL/localhost/host.docker.internal}"
SCANNER_SONAR_URL="${SCANNER_SONAR_URL/127.0.0.1/host.docker.internal}"

# Resolve Lombok JAR so SonarJava recognizes @Data / @Builder annotations
LOMBOK_ARGS=()
LOMBOK_HOST_JAR=$(find "${HOME}/.m2/repository/org/projectlombok/lombok" -name "lombok-*.jar" ! -name "*-sources.jar" ! -name "*-javadoc.jar" 2>/dev/null | head -n 1 || true)
DOCKER_M2_MOUNT=()
if [ -n "${LOMBOK_HOST_JAR}" ]; then
  LOMBOK_REL="${LOMBOK_HOST_JAR#"${HOME}/.m2/"}"
  DOCKER_M2_MOUNT=(-v "${HOME}/.m2:/opt/m2:ro")
  LOMBOK_ARGS=("-Dsonar.java.libraries=/opt/m2/${LOMBOK_REL}")
fi

echo "==> Running SonarQube analysis against ${SONAR_HOST_URL} (Quality Gate enforcement ON)..."
docker run --rm \
  --add-host=host.docker.internal:host-gateway \
  -e SONAR_HOST_URL="${SCANNER_SONAR_URL}" \
  -e SONAR_TOKEN="${SONAR_TOKEN}" \
  -v "${ROOT_DIR}:/usr/src" \
  "${DOCKER_M2_MOUNT[@]}" \
  sonarsource/sonar-scanner-cli:latest \
  "${LOMBOK_ARGS[@]}" \
  -Dsonar.qualitygate.wait=true \
  -Dsonar.qualitygate.timeout=300

