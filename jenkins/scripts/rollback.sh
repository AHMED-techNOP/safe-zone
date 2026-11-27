#!/usr/bin/env bash
# ==============================================================================
# Buy-01 Platform — Automated Deployment Rollback Script
# Reverts failed container deployment to previous stable state
# ==============================================================================

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"

echo "=========================================================="
echo " [ALERT] INITIATING AUTOMATED DEPLOYMENT ROLLBACK"
echo "=========================================================="

cd "$PROJECT_ROOT"

# Step 1: Force remove current and orphaned containers
echo "Step 1: Stopping failed containers..."
docker rm -f buy01-discovery buy01-gateway buy01-user-service buy01-product-service buy01-media-service buy01-frontend buy01-mongodb buy01-zookeeper buy01-kafka 2>/dev/null || true
docker-compose down --remove-orphans || true

# Step 2: Restore backup images if tagged (:previous tag)
echo "Step 2: Checking for previous stable images (:previous tag)..."
SERVICES=("api-gateway" "user-service" "product-service" "media-service" "discovery-service")

for svc in "${SERVICES[@]}"; do
    for prefix in "buy01" "buy-01"; do
        img_name="${prefix}-${svc}"
        if docker image inspect "${img_name}:previous" >/dev/null 2>&1; then
            echo "Restoring ${img_name}:latest from ${img_name}:previous..."
            docker tag "${img_name}:previous" "${img_name}:latest"
            break
        fi
    done
done

# Step 3: Bring up containers with the restored images
echo "Step 3: Relaunching services with restored configuration..."
docker-compose up -d --force-recreate

# Step 4: Verify health of rolled-back services
echo "Step 4: Running health check on restored services..."
if bash "$SCRIPT_DIR/health-check.sh"; then
    echo "=========================================================="
    echo " [SUCCESS] Rollback completed. System restored to stable state."
    echo "=========================================================="
    exit 0
else
    echo "=========================================================="
    echo " [ERROR] Rollback failed. Manual intervention required!"
    echo "=========================================================="
    exit 1
fi
