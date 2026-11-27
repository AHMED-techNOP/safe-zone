#!/usr/bin/env bash
# ==============================================================================
# Buy-01 Platform — Pipeline Notification Script
# Emits rich notifications for build, test, and deployment statuses
# ==============================================================================

set -euo pipefail

STATUS="${1:-UNKNOWN}"
STAGE="${2:-PIPELINE}"
DETAILS="${3:-No additional details provided}"

BUILD_NUM="${BUILD_NUMBER:-local}"
JOB_NAME="${JOB_NAME:-buy-01-ci-cd}"
BUILD_URL="${BUILD_URL:-http://localhost:8080}"
GIT_BRANCH="${GIT_BRANCH:-main}"
ENV_NAME="${ENVIRONMENT:-dev}"

TIMESTAMP=$(date -u +"%Y-%m-%d %H:%M:%S UTC")

echo "=========================================================="
echo " [PIPELINE NOTIFICATION] Status: $STATUS | Stage: $STAGE"
echo " Time:        $TIMESTAMP"
echo " Job:         $JOB_NAME #$BUILD_NUM"
echo " Branch:      $GIT_BRANCH"
echo " Environment: $ENV_NAME"
echo " Details:     $DETAILS"
echo " URL:         $BUILD_URL"
echo "=========================================================="

# If SLACK_WEBHOOK_URL is provided in environment / Jenkins credentials, send webhook
if [[ -n "${SLACK_WEBHOOK_URL:-}" ]]; then
    COLOR="#36a64f" # green
    if [[ "$STATUS" == "FAILURE" ]] || [[ "$STATUS" == "FAILED" ]]; then
        COLOR="#dc3545" # red
    elif [[ "$STATUS" == "UNSTABLE" ]]; then
        COLOR="#ffc107" # yellow
    fi

    PAYLOAD=$(cat <<EOF
{
  "attachments": [
    {
      "color": "$COLOR",
      "title": "Buy-01 CI/CD Pipeline - $STATUS",
      "title_link": "$BUILD_URL",
      "fields": [
        {"title": "Job", "value": "$JOB_NAME #$BUILD_NUM", "short": true},
        {"title": "Stage", "value": "$STAGE", "short": true},
        {"title": "Branch", "value": "$GIT_BRANCH", "short": true},
        {"title": "Environment", "value": "$ENV_NAME", "short": true},
        {"title": "Details", "value": "$DETAILS", "short": false}
      ],
      "footer": "Buy-01 DevOps Automation",
      "ts": $(date +%s)
    }
  ]
}
EOF
)

    curl -s -X POST -H 'Content-type: application/json' --data "$PAYLOAD" "$SLACK_WEBHOOK_URL" > /dev/null || true
    echo "Webhook notification dispatched."
fi

