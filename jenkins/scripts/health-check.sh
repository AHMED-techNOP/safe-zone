#!/usr/bin/env bash
# ==============================================================================
# Buy-01 Platform — Microservices Health Check Script
# Validates all service actuator endpoints with retries and exponential backoff
# Supports both direct host execution and inside-Docker execution
# ==============================================================================

set -euo pipefail

MAX_RETRIES=15
RETRY_DELAY=4

# Service endpoint list: Name | URL | Expected status
SERVICES=(
    "discovery-service|http://localhost:8761/actuator/health|UP"
    "user-service|http://localhost:8081/actuator/health|UP"
    "product-service|http://localhost:8082/actuator/health|UP"
    "media-service|http://localhost:8083/actuator/health|UP"
    "api-gateway|https://localhost:8443/actuator/health|UP"
)

echo "=========================================================="
echo " Starting Microservices Health Checks..."
echo "=========================================================="

all_passed=true

for entry in "${SERVICES[@]}"; do
    IFS="|" read -r name url expected <<< "$entry"
    echo -n "Checking $name ($url)... "

    success=false
    for attempt in $(seq 1 $MAX_RETRIES); do
        # Try primary URL (localhost), then fallback to host.docker.internal if inside container
        response=$(curl -k -s -m 5 "$url" 2>/dev/null || curl -k -s -m 5 "${url/localhost/host.docker.internal}" 2>/dev/null || echo "")

        if [[ "$response" =~ "\"status\":\"$expected\"" ]] || [[ "$response" =~ "\"status\": \"$expected\"" ]]; then
            echo " [OK] (attempt $attempt)"
            success=true
            break
        fi

        sleep $RETRY_DELAY
    done

    if [[ "$success" != "true" ]]; then
        echo " [FAILED] after $MAX_RETRIES attempts!"
        all_passed=false
    fi
done

echo "=========================================================="
if [[ "$all_passed" == "true" ]]; then
    echo " All microservices are healthy and reporting UP!"
    echo "=========================================================="
    exit 0
else
    echo " Health check failed! One or more services are DOWN."
    echo "=========================================================="
    exit 1
fi
