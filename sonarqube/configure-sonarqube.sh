#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="${SCRIPT_DIR}/.env"

SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SONAR_ADMIN_USER="${SONAR_ADMIN_USER:-admin}"
SONAR_ADMIN_PASSWORD="${SONAR_ADMIN_PASSWORD:-SafeZoneAdmin!2026}"
SONAR_CI_USER="${SONAR_CI_USER:-safezone-ci}"
SONAR_CI_PASSWORD="${SONAR_CI_PASSWORD:-SafeZoneCI!2026}"
SONAR_PROJECT_KEY="${SONAR_PROJECT_KEY:-safe-zone-buy01}"
SONAR_PROJECT_NAME="${SONAR_PROJECT_NAME:-SafeZone - Buy01 E-Commerce Microservices}"
QUALITY_GATE_NAME="SafeZone Quality Gate"
WEBHOOK_URL="${WEBHOOK_URL:-http://host.docker.internal:8080/sonarqube-webhook/}"

echo "Waiting for SonarQube at ${SONAR_HOST_URL}..."
for i in $(seq 1 40); do
  if curl -sf "${SONAR_HOST_URL}/api/system/status" | grep -q '"status":"UP"'; then
    echo "SonarQube is UP."
    break
  fi
  if [ "$i" -eq 40 ]; then
    echo "ERROR: SonarQube did not become ready in time." >&2
    exit 1
  fi
  sleep 3
done

# 1. Determine active admin password (default 'admin' vs configured SONAR_ADMIN_PASSWORD)
if curl -sf -u "${SONAR_ADMIN_USER}:admin" "${SONAR_HOST_URL}/api/authentication/validate" | grep -q '"valid":true'; then
  echo "Changing default admin password..."
  curl -sf -u "${SONAR_ADMIN_USER}:admin" -X POST "${SONAR_HOST_URL}/api/users/change_password" \
    --data-urlencode "login=${SONAR_ADMIN_USER}" \
    --data-urlencode "previousPassword=admin" \
    --data-urlencode "password=${SONAR_ADMIN_PASSWORD}"
  echo "Admin password updated."
elif curl -sf -u "${SONAR_ADMIN_USER}:${SONAR_ADMIN_PASSWORD}" "${SONAR_HOST_URL}/api/authentication/validate" | grep -q '"valid":true'; then
  echo "Admin password already configured."
else
  echo "ERROR: Unable to authenticate as ${SONAR_ADMIN_USER}." >&2
  exit 1
fi

AUTH="${SONAR_ADMIN_USER}:${SONAR_ADMIN_PASSWORD}"

# 2. Enforce authentication & tighten permissions (Security audit)
echo "Enforcing authentication and private project visibility..."
curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/settings/set" \
  --data-urlencode "key=sonar.forceAuthentication" \
  --data-urlencode "value=true"

curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/projects/update_default_visibility" \
  --data-urlencode "projectVisibility=private"

# Remove Anyone group permissions from global & default template
for perm in scan provisioning applicationcreator portfoliocreator admin gateadmin profileadmin; do
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/permissions/remove_group" \
    --data-urlencode "groupName=Anyone" \
    --data-urlencode "permission=${perm}" >/dev/null 2>&1 || true
done

DEFAULT_TEMPLATE_ID=$(curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/permissions/search_templates" | \
  python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('defaultTemplates',[{}])[0].get('templateId',''))")
if [ -n "${DEFAULT_TEMPLATE_ID}" ]; then
  for perm in user codeviewer issueadmin securityhotspotadmin admin scan; do
    curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/permissions/remove_group_from_template" \
      --data-urlencode "templateId=${DEFAULT_TEMPLATE_ID}" \
      --data-urlencode "groupName=Anyone" \
      --data-urlencode "permission=${perm}" >/dev/null 2>&1 || true
  done
fi

# 3. Create dedicated non-admin CI user (least privilege)
if ! curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/users/search?q=${SONAR_CI_USER}" | grep -q "\"login\":\"${SONAR_CI_USER}\""; then
  echo "Creating dedicated CI user '${SONAR_CI_USER}'..."
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/users/create" \
    --data-urlencode "login=${SONAR_CI_USER}" \
    --data-urlencode "name=SafeZone CI Scanner" \
    --data-urlencode "password=${SONAR_CI_PASSWORD}" >/dev/null
fi

# 4. Create private multi-service project
if ! curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/projects/search?projects=${SONAR_PROJECT_KEY}" | grep -q "\"key\":\"${SONAR_PROJECT_KEY}\""; then
  echo "Creating SonarQube project '${SONAR_PROJECT_KEY}'..."
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/projects/create" \
    --data-urlencode "project=${SONAR_PROJECT_KEY}" \
    --data-urlencode "name=${SONAR_PROJECT_NAME}" \
    --data-urlencode "visibility=private" \
    --data-urlencode "mainBranch=main" >/dev/null
else
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/projects/update_visibility" \
    --data-urlencode "project=${SONAR_PROJECT_KEY}" \
    --data-urlencode "visibility=private" >/dev/null
fi

# Grant least-privilege permissions on project to CI user, remove Anyone
for perm in user codeviewer scan; do
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/permissions/remove_group" \
    --data-urlencode "projectKey=${SONAR_PROJECT_KEY}" \
    --data-urlencode "groupName=Anyone" \
    --data-urlencode "permission=${perm}" >/dev/null 2>&1 || true
done

curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/permissions/add_user" \
  --data-urlencode "projectKey=${SONAR_PROJECT_KEY}" \
  --data-urlencode "login=${SONAR_CI_USER}" \
  --data-urlencode "permission=scan" >/dev/null

curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/permissions/add_user" \
  --data-urlencode "projectKey=${SONAR_PROJECT_KEY}" \
  --data-urlencode "login=${SONAR_CI_USER}" \
  --data-urlencode "permission=user" >/dev/null

# 5. Configure custom Quality Gate
QG_ID=$(curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/qualitygates/list" | \
  python3 -c "import sys,json; qgs=[q for q in json.load(sys.stdin)['qualitygates'] if q['name']=='${QUALITY_GATE_NAME}']; print(qgs[0]['id'] if qgs else '')")

if [ -z "${QG_ID}" ]; then
  echo "Creating Quality Gate '${QUALITY_GATE_NAME}'..."
  QG_DATA=$(curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualitygates/create" \
    --data-urlencode "name=${QUALITY_GATE_NAME}")
  QG_ID=$(echo "${QG_DATA}" | python3 -c "import sys,json; print(json.load(sys.stdin)['id'])")
else
  echo "Using existing Quality Gate '${QUALITY_GATE_NAME}' (${QG_ID})..."
fi

EXISTING_CONDITIONS=$(curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/qualitygates/show?id=${QG_ID}" | \
  python3 -c "import sys,json; print(' '.join(c['metric'] for c in json.load(sys.stdin).get('conditions',[])))")

add_qg_condition() {
  local metric="$1"
  local op="$2"
  local error="$3"
  if [[ " ${EXISTING_CONDITIONS} " == *" ${metric} "* ]]; then
    return 0
  fi
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualitygates/create_condition" \
    --data-urlencode "gateId=${QG_ID}" \
    --data-urlencode "metric=${metric}" \
    --data-urlencode "op=${op}" \
    --data-urlencode "error=${error}" >/dev/null
}

# New Code conditions (CaYC defaults + explicit checks)
add_qg_condition "new_security_rating" "GT" "1"
add_qg_condition "new_reliability_rating" "GT" "1"
add_qg_condition "new_maintainability_rating" "GT" "1"
add_qg_condition "new_security_hotspots_reviewed" "LT" "100"
add_qg_condition "new_coverage" "LT" "80"
add_qg_condition "new_duplicated_lines_density" "GT" "3"

# Overall Code conditions (fail CI on major vulnerabilities, bugs, code smells, or low coverage)
add_qg_condition "security_rating" "GT" "1"
add_qg_condition "reliability_rating" "GT" "1"
add_qg_condition "sqale_rating" "GT" "1"
add_qg_condition "blocker_violations" "GT" "0"
add_qg_condition "critical_violations" "GT" "0"
add_qg_condition "coverage" "LT" "50"
add_qg_condition "duplicated_lines_density" "GT" "5"

curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualitygates/set_as_default" \
  --data-urlencode "id=${QG_ID}" >/dev/null

curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualitygates/select" \
  --data-urlencode "projectKey=${SONAR_PROJECT_KEY}" \
  --data-urlencode "gateId=${QG_ID}" >/dev/null

# 6. Configure Custom Quality Profiles (extending Sonar way)
configure_profile() {
  local lang="$1"
  local profile_name="$2"
  local exists
  exists=$(curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/qualityprofiles/search?language=${lang}" | \
    python3 -c "import sys,json; ps=[p for p in json.load(sys.stdin)['profiles'] if p['name']=='${profile_name}']; print(ps[0]['key'] if ps else '')")
  if [ -z "${exists}" ]; then
    echo "Creating Quality Profile '${profile_name}' (${lang})..."
    curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualityprofiles/create" \
      --data-urlencode "language=${lang}" \
      --data-urlencode "name=${profile_name}" >/dev/null
    curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualityprofiles/change_parent" \
      --data-urlencode "language=${lang}" \
      --data-urlencode "qualityProfile=${profile_name}" \
      --data-urlencode "parentQualityProfile=Sonar way" >/dev/null
  fi
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/qualityprofiles/add_project" \
    --data-urlencode "language=${lang}" \
    --data-urlencode "qualityProfile=${profile_name}" \
    --data-urlencode "project=${SONAR_PROJECT_KEY}" >/dev/null
}

configure_profile "java" "SafeZone Java"
configure_profile "ts" "SafeZone TypeScript"

# 7. Configure Webhook for CI pipeline quality gate callback
EXISTING_WH=$(curl -sf -u "${AUTH}" "${SONAR_HOST_URL}/api/webhooks/list?project=${SONAR_PROJECT_KEY}" | \
  python3 -c "import sys,json; ws=[w for w in json.load(sys.stdin).get('webhooks',[]) if w['name']=='Jenkins-CI-Webhook']; print(ws[0]['key'] if ws else '')")
if [ -z "${EXISTING_WH}" ]; then
  echo "Creating SonarQube Webhook for CI..."
  curl -sf -u "${AUTH}" -X POST "${SONAR_HOST_URL}/api/webhooks/create" \
    --data-urlencode "name=Jenkins-CI-Webhook" \
    --data-urlencode "project=${SONAR_PROJECT_KEY}" \
    --data-urlencode "url=${WEBHOOK_URL}" >/dev/null
fi

# 8. Generate Project Analysis Token for CI user (scoped to safe-zone-buy01)
TOKEN_NAME="safezone-ci-token"
CI_AUTH="${SONAR_CI_USER}:${SONAR_CI_PASSWORD}"
curl -sf -u "${CI_AUTH}" -X POST "${SONAR_HOST_URL}/api/user_tokens/revoke" \
  --data-urlencode "name=test-token" >/dev/null 2>&1 || true
curl -sf -u "${CI_AUTH}" -X POST "${SONAR_HOST_URL}/api/user_tokens/revoke" \
  --data-urlencode "name=${TOKEN_NAME}" >/dev/null 2>&1 || true

SONAR_TOKEN=$(curl -sf -u "${CI_AUTH}" -X POST "${SONAR_HOST_URL}/api/user_tokens/generate" \
  --data-urlencode "name=${TOKEN_NAME}" \
  --data-urlencode "type=PROJECT_ANALYSIS_TOKEN" \
  --data-urlencode "projectKey=${SONAR_PROJECT_KEY}" | python3 -c "import sys,json; print(json.load(sys.stdin)['token'])")

cat > "${ENV_FILE}" <<EOF
SONAR_HOST_URL=${SONAR_HOST_URL}
SONAR_ADMIN_USER=${SONAR_ADMIN_USER}
SONAR_ADMIN_PASSWORD=${SONAR_ADMIN_PASSWORD}
SONAR_CI_USER=${SONAR_CI_USER}
SONAR_CI_PASSWORD=${SONAR_CI_PASSWORD}
SONAR_PROJECT_KEY=${SONAR_PROJECT_KEY}
SONAR_DB_NAME=sonarqube
SONAR_JDBC_USERNAME=sonar
SONAR_JDBC_PASSWORD=sonar_secure_pass
SONAR_TOKEN=${SONAR_TOKEN}
EOF

chmod 600 "${ENV_FILE}"
echo "SonarQube configuration complete. Credentials and token saved to ${ENV_FILE}"
