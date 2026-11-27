# Buy-01 Platform — Jenkins CI/CD Pipeline & Audit Guide

This document describes the complete **Continuous Integration (CI)** and **Continuous Deployment (CD)** pipeline built with **Jenkins** for the **Buy-01 E-Commerce Microservices Platform**.

---

## 🏗️ 1. CI/CD Architecture Overview

```
                                  GIT REPOSITORY (GitHub / Local Git)
                                                  │
                                                  │  Webhook / Poll SCM (Every 5m)
                                                  ▼
┌────────────────────────────────────────────────────────────────────────────────────────┐
│                                   JENKINS CONTROLLER                                   │
│                                                                                        │
│  [ Stage 1: Checkout ] ─────────► Git clone & commit log                               │
│            │                                                                           │
│            ▼                                                                           │
│  [ Stage 2: Prepare Deps ] ─────► Maven resolve & npm ci                               │
│            │                                                                           │
│            ▼                                                                           │
│  [ Stage 3: Build Backend ] ────► Parallel compile (Discovery, Gateway, User,          │
│            │                      Product, Media services)                             │
│            ▼                                                                           │
│  [ Stage 4: Automated Tests ] ──► Parallel execution:                                  │
│            │                      ├─ Backend: JUnit 5 test suites                      │
│            │                      └─ Frontend: Karma / Jasmine in ChromeHeadless       │
│            │                      * Halts pipeline on any test failure                 │
│            │                      * Publishes JUnit XML test reports                   │
│            ▼                                                                           │
│  [ Stage 5: Package ] ──────────► mvn package (JARs) & ng build (Angular dist)         │
│            │                                                                           │
│            ▼                                                                           │
│  [ Stage 6: Docker Build ] ─────► Tag existing images (:previous) for rollback safety   │
│            │                      docker-compose build (all service images)            │
│            ▼                                                                           │
│  [ Stage 7: Deploy ] ───────────► docker-compose down & docker-compose up -d           │
│            │                                                                           │
│            ▼                                                                           │
│  [ Stage 8: Health Verification]                                                       │
│            │                                                                           │
│            ├───► ALL PASS ──────► [ Post: Success ] ──► Email / Webhook Notification   │
│            │                                                                           │
│            └───► ANY FAIL ──────► [ Automated Rollback ]                               │
│                                   └─ Reverts to :previous images & relaunches          │
│                                   └─ [ Post: Failure ] ──► Alert Notification          │
└────────────────────────────────────────────────────────────────────────────────────────┘
```

---

## 🚀 2. Quick Setup Instructions

### Step 1: Start Jenkins & Distributed Agent via Docker Compose

From the project root:

```bash
docker compose -f jenkins/docker-compose.jenkins.yml up -d --build
```

This starts:
* **`buy01-jenkins-master`**: Jenkins Controller on `http://localhost:8080` (pre-configured with Java 21, Maven, Node.js 20, Angular CLI 17, Chromium, Docker CLI).
* **`buy01-jenkins-agent`**: Dedicated build agent for distributed build execution (Bonus).

### Step 2: Access Jenkins Dashboard

1. Open your browser and go to `http://localhost:8080`.
2. To retrieve the initial admin password (if prompted):
   ```bash
   docker exec -it buy01-jenkins-master cat /var/jenkins_home/secrets/initialAdminPassword
   ```

### Step 3: Create the Pipeline Job

1. Click **New Item** on Jenkins.
2. Enter item name: **`buy-01-pipeline`**, select **Pipeline**, and click **OK**.
3. In **General**:
   - Check **This project is parameterized** (already handled automatically by `Jenkinsfile`).
4. In **Build Triggers**:
   - Check **Poll SCM** with schedule: `H/5 * * * *` (or **GitHub hook trigger for GITScm polling**).
5. In **Pipeline**:
   - Definition: **Pipeline script from SCM**
   - SCM: **Git**
   - Repository URL: your repository path or `https://github.com/your-username/buy-01.git`
   - Branch Specifier: `*/main`
   - Script Path: `Jenkinsfile`
6. Click **Save**.
7. Click **Build with Parameters** and click **Build** to trigger the initial run!

---

## 🧪 3. Automated Testing Details

### Backend Unit Tests (JUnit 5)

Tests are located across the three microservices:
* **`user-service`**:
  * [`UserServiceTest.java`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/test/java/com/buy01/userservice/service/UserServiceTest.java) — Tests registration, login, profile retrieval, duplicate username/email conflicts.
  * [`UserControllerTest.java`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/test/java/com/buy01/userservice/controller/UserControllerTest.java) — MockMvc REST API tests for `/auth/register`, `/auth/login`, and `/me`.
  * [`JwtUtilTest.java`](file:///Users/mac/Desktop/buy-01/backend/user-service/src/test/java/com/buy01/userservice/security/JwtUtilTest.java) — Validates JWT generation, claim parsing, and rejection of invalid signatures.
* **`product-service`**:
  * [`ProductServiceTest.java`](file:///Users/mac/Desktop/buy-01/backend/product-service/src/test/java/com/buy01/productservice/service/ProductServiceTest.java) — Tests CRUD operations, ownership validation (only seller owner can modify/delete), and image linking.
  * [`ProductControllerTest.java`](file:///Users/mac/Desktop/buy-01/backend/product-service/src/test/java/com/buy01/productservice/controller/ProductControllerTest.java) — MockMvc REST tests for public catalog and seller-only operations.
* **`media-service`**:
  * [`FileStorageHelperTest.java`](file:///Users/mac/Desktop/buy-01/backend/media-service/src/test/java/com/buy01/mediaservice/util/FileStorageHelperTest.java) — Tests 2MB limit enforcement, non-image rejection, directory traversal sanitization, and magic-byte content sniffing.
  * [`MediaServiceTest.java`](file:///Users/mac/Desktop/buy-01/backend/media-service/src/test/java/com/buy01/mediaservice/service/MediaServiceTest.java) — Tests image storage, retrieval, and ownership-protected deletion.

To run backend tests locally:
```bash
cd backend/user-service && mvn test
cd backend/product-service && mvn test
cd backend/media-service && mvn test
```

### Frontend Unit Tests (Angular / Karma / Jasmine)

Tests are configured with `karma-junit-reporter` for CI integration:
* [`auth.service.spec.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/services/auth.service.spec.ts) — Token storage, expiry rejection, role checks.
* [`product.service.spec.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/services/product.service.spec.ts) — Product fetching, creation, deletion.
* [`media.service.spec.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/services/media.service.spec.ts) — 2MB file validation, MIME type checks, image upload.
* [`auth.guard.spec.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/guards/auth.guard.spec.ts) — Route guards for authenticated users, sellers, and guests.
* [`auth.interceptor.spec.ts`](file:///Users/mac/Desktop/buy-01/frontend/src/app/interceptors/auth.interceptor.spec.ts) — Bearer token injection, 401 handling, 403 handling.

To run frontend tests in headless mode:
```bash
cd frontend && npm run test:ci
```

---

## 🛡️ 4. Deployment, Health Checks & Automated Rollback

### Automated Deployment
The `Deploy` stage executes:
```bash
docker-compose down --remove-orphans || true
docker-compose up -d
```
All infrastructure (MongoDB, Zookeeper, Kafka) and microservices (`discovery-service`, `api-gateway`, `user-service`, `product-service`, `media-service`) are launched.

### Pre-Deployment Backup
Before running `docker-compose build`, existing running images are tagged with `:previous`:
```bash
docker tag buy01-user-service:latest buy01-user-service:previous
```

### Health Verification Script (`jenkins/scripts/health-check.sh`)
Pings every service's `/actuator/health` with exponential retries:
* `http://localhost:8761/actuator/health` (Discovery Service)
* `http://localhost:8081/actuator/health` (User Service)
* `http://localhost:8082/actuator/health` (Product Service)
* `http://localhost:8083/actuator/health` (Media Service)
* `https://localhost:8443/actuator/health` (API Gateway)

### Automated Rollback Script (`jenkins/scripts/rollback.sh`)
If any health check fails:
1. Shuts down the failed containers.
2. Restores `:latest` from `:previous` images.
3. Relaunches `docker-compose up -d`.
4. Re-verifies health.
5. Halts the Jenkins build with a failure status and alerts the team.

---

## 🔔 5. Notifications

Configured in `Jenkinsfile` and [`jenkins/scripts/notify.sh`](file:///Users/mac/Desktop/buy-01/jenkins/scripts/notify.sh):
1. **Email Notifications (`emailext`)**: Sent to developers on build success or failure with build details and console link.
2. **Webhook Notifications (Slack / Teams / Discord)**: If `SLACK_WEBHOOK_URL` is set, a rich colored message card is sent with branch, commit, stage, environment, and error details.

---

## 📝 6. Audit Defense & Evaluation Checklist

Use this section during your evaluation/audit presentation:

### Functional Questions

| Audit Question | How to Demonstrate / Verify |
| :--- | :--- |
| **Does the pipeline initiate and run successfully from start to finish?** | Trigger a build via **Build with Parameters** in Jenkins. Walk the evaluator through the pipeline view showing every stage green: Checkout ➔ Prepare ➔ Build Backend ➔ Tests ➔ Package ➔ Docker Build ➔ Deploy ➔ Health Verification ➔ Post Actions. |
| **Does Jenkins respond appropriately to build errors?** | Demonstrate by introducing an intentional error: e.g., break a test in `UserServiceTest.java` (change `assertEquals("mock-jwt", ...)` to `"wrong"`). Push or trigger build. Show that stage `Automated Tests` turns RED, stages `Deploy` and `Package` are skipped, and the pipeline halts with failure status. |
| **Are tests run automatically during execution? Does the pipeline halt on test failure?** | Point to the `Automated Tests` stage in `Jenkinsfile`. Show JUnit test reports in Jenkins (sidebar: **Test Result**). Show the test breakdown per service and total tests executed. |
| **Does a new commit and push automatically trigger the pipeline?** | Show `triggers { pollSCM('H/5 * * * *') }` in `Jenkinsfile` or the GitHub Webhook configuration. Make a minor commit (e.g. update README), push, and show Jenkins detecting the commit and triggering a build automatically. |
| **Is the application deployed automatically? Is there a rollback strategy in place?** | Show stage `Deploy` running `docker-compose up -d`. Show stage `Health Verification` calling `jenkins/scripts/health-check.sh`. Show `jenkins/scripts/rollback.sh` and explain how `:previous` image tagging works if health checks fail. |

### Security Questions

| Audit Question | How to Demonstrate / Verify |
| :--- | :--- |
| **Are permissions set appropriately on Jenkins dashboard?** | Show **Manage Jenkins ➔ Security ➔ Authorization**: Matrix-based security or Role-Based Authorization Strategy is enabled. Anonymous users cannot configure jobs or delete builds; authentication is required. |
| **Is sensitive data secured using Jenkins secrets or environment variables?** | Show **Manage Jenkins ➔ Credentials**: Secret text/files (e.g., `jwt.secret`, `mongodb_uri`, `slack_webhook`) are stored securely in Jenkins Credential Store and injected via `withCredentials` in the pipeline rather than hardcoded in the codebase. |

### Code Quality and Standards

| Audit Question | How to Demonstrate / Verify |
| :--- | :--- |
| **Is the code/script well-organized and understandable?** | Open [`Jenkinsfile`](file:///Users/mac/Desktop/buy-01/Jenkinsfile). Point out clear stage names, parallel build blocks, options (`timestamps`, `buildDiscarder`, `disableConcurrentBuilds`), clean exception handling, and modular shell scripts in `jenkins/scripts/`. |
| **Are test reports clear, comprehensive, and stored for future reference?** | In Jenkins, click on any completed build ➔ **Test Result**. Show the JUnit XML results parsed from `backend/*/target/surefire-reports/*.xml` and `frontend/test-results/*.xml`. Show test trends across builds. |
| **Are notifications triggered on build and deployment events?** | Show the `post { success { ... } failure { ... } }` blocks in `Jenkinsfile`. Show the console logs outputting rich notification summaries from `jenkins/scripts/notify.sh`. |

### Bonus Features

| Audit Question | How to Demonstrate / Verify |
| :--- | :--- |
| **Are parameterized builds implemented?** | Click **Build with Parameters** in Jenkins. Show the customizable options: `ENVIRONMENT` (`dev`, `staging`, `production`), `SKIP_TESTS` (checkbox), `FORCE_DEPLOY` (checkbox), and `AGENT_LABEL`. |
| **Are distributed builds implemented?** | Show `jenkins/docker-compose.jenkins.yml` with `jenkins-agent` (`jenkins/inbound-agent`). Show **Manage Jenkins ➔ Nodes** with multiple agents configured for parallel/distributed task execution. |

