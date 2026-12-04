# SafeZone Project Guide (Beginner-Friendly)

Welcome! This document explains **everything that was built and configured** for the **SafeZone** project—in plain, beginner-friendly language—so you understand how every piece works and can confidently explain it during an audit.

---

## 1. What Is the Goal of SafeZone?

Your platform (**Buy-01**) is an e-commerce app made of **6 separate services** (5 Java Spring Boot microservices + 1 Angular frontend):
1. `discovery-service` (Eureka server that helps services find each other)
2. `api-gateway` (entry point that checks JWT login tokens and routes requests)
3. `user-service` (user registration, login, profiles)
4. `product-service` (creating, reading, updating, deleting products)
5. `media-service` (uploading and serving product images)
6. `frontend` (the Angular website users see)

The goal of **SafeZone** is to put an automated **"code quality and security inspector"** in front of your codebase using **SonarQube**. Whenever anyone writes code, pushes to GitHub, or opens a Pull Request:
- Tests run automatically and measure how much of the code is tested (**Code Coverage**).
- SonarQube scans every line for **Bugs**, **Security Vulnerabilities**, **Security Hotspots**, **Code Smells** (messy/hard-to-maintain code), and **Duplicated Code**.
- If the code fails the **Quality Gate** (our strict rules), the CI/CD pipeline **fails automatically** so bad or insecure code cannot be merged!

---

## 2. Everything We Built & Changed (Step by Step)

### Step 1: Running SonarQube with Docker
- **File**: [docker-compose.sonarqube.yml](file:///Users/mac/Desktop/safe-zone/sonarqube/docker-compose.sonarqube.yml)
- **What it does**:
  - Starts **PostgreSQL 15** (`buy01-sonarqube-db`), a database where SonarQube stores all scan history, user accounts, rules, and metrics.
  - Starts **SonarQube LTS Community** (`buy01-sonarqube`) on port **`9000`**, so you can open the dashboard in your browser at `http://localhost:9000`.
  - Uses Docker **volumes** (`sonarqube_db_data`, `sonarqube_data`, `sonarqube_extensions`, `sonarqube_logs`) so your data is saved even if you restart the containers.
  - Tunes JVM memory (`-Xms256m -Xmx512m`) so SonarQube runs smoothly inside Docker Desktop without running out of RAM.

### Step 2: Locking Down Security & Configuring SonarQube
- **Files**: [configure-sonarqube.sh](file:///Users/mac/Desktop/safe-zone/sonarqube/configure-sonarqube.sh), [.env.example](file:///Users/mac/Desktop/safe-zone/sonarqube/.env.example)
- **What it does** (via SonarQube's REST API):
  1. **Changes the default `admin` password** from `admin` to `SafeZoneAdmin!2026` (stored locally in `sonarqube/.env`, which is **never committed to Git** because it is listed in [.gitignore](file:///Users/mac/Desktop/safe-zone/.gitignore)).
  2. **Blocks anonymous access** (`sonar.forceAuthentication=true` + removes all permissions from the `Anyone` group). Anyone visiting `http://localhost:9000` without logging in gets `HTTP 401` and cannot view code or scan results.
  3. **Creates a private project**: `safe-zone-buy01` (*SafeZone - Buy01 E-Commerce Microservices*) with `visibility=private`.
  4. **Creates a least-privilege CI user** (`safezone-ci`) and generates a **Project Analysis Token** (`PROJECT_ANALYSIS_TOKEN`) scoped only to `safe-zone-buy01`. This token lets CI pipelines upload scans without having full admin rights.
  5. **Creates custom Quality Profiles**: `SafeZone Java` (479 rules) and `SafeZone TypeScript` (208 rules), inheriting from `Sonar way`, and attaches them to `safe-zone-buy01`.
  6. **Creates a strict Quality Gate (`SafeZone Quality Gate`)**:
     - On **New Code**: Security Rating = A, Reliability Rating = A, Maintainability Rating = A, Security Hotspots Reviewed = 100%, Coverage ≥ 80%, Duplications ≤ 3%.
     - On **Overall Code**: Security Rating = A, Reliability Rating = A, Maintainability Rating = A, Blocker Violations = 0, Critical Violations = 0, Coverage ≥ 50%, Duplications ≤ 5%.
  7. **Registers a Webhook** (`Jenkins-CI-Webhook`) pointing to `http://host.docker.internal:8080/sonarqube-webhook/` so SonarQube notifies Jenkins as soon as an analysis report finishes processing.

### Step 3: Multi-Service Scanning & Test Coverage
- **Files**:
  - [sonar-project.properties](file:///Users/mac/Desktop/safe-zone/sonar-project.properties)
  - [backend/pom.xml](file:///Users/mac/Desktop/safe-zone/backend/pom.xml) (aggregator POM to build/test all 5 backend services in one command)
  - `jacoco-maven-plugin` (`0.8.12`) added to each service's `pom.xml` (`discovery-service`, `api-gateway`, `user-service`, `product-service`, `media-service`) to produce `target/site/jacoco/jacoco.xml` coverage reports.
  - [frontend/karma.conf.js](file:///Users/mac/Desktop/safe-zone/frontend/karma.conf.js) & [frontend/package.json](file:///Users/mac/Desktop/safe-zone/frontend/package.json): added `lcovonly` reporter and `--code-coverage` to `npm run test:ci` so Angular generates `coverage/frontend/lcov.info`.
  - [run-sonar-scan.sh](file:///Users/mac/Desktop/safe-zone/sonarqube/run-sonar-scan.sh): helper script that runs all backend + frontend tests and then runs `sonarsource/sonar-scanner-cli` with `-Dsonar.qualitygate.wait=true`.
- **Why `-Dsonar.qualitygate.wait=true` matters**: Without it, the scanner just uploads the report and exits `0` immediately. With `qualitygate.wait=true`, the scanner waits for SonarQube to evaluate the Quality Gate and **fails the build (non-zero exit code)** if any threshold is violated.
- **Lombok classpath resolution**: Passing `lombok-*.jar` via `-Dsonar.java.libraries` lets SonarQube understand `@Data` and `@Builder` annotations so it does not falsely flag Lombok-managed DTO/model fields as unused.

### Step 4: CI/CD Automation (GitHub Actions & Jenkins)
- **GitHub Actions**: [.github/workflows/sonar-ci.yml](file:///Users/mac/Desktop/safe-zone/.github/workflows/sonar-ci.yml)
  - Triggers automatically on **every `push`** (all branches), **every `pull_request`** (all branches), and on a **daily `schedule` (`cron: "0 2 * * *"`)** for continuous monitoring.
  - Runs `mvn -B -f backend/pom.xml test`, `npm ci && npm run test:ci`, and `SonarSource/sonarqube-scan-action@v4` with `-Dsonar.qualitygate.wait=true`.
  - Note: GitHub-hosted runners run in the cloud, so to let GitHub Actions reach your local Dockerized SonarQube, configure GitHub repository secrets `SONAR_HOST_URL` (e.g., via a tunnel like `ngrok`/`cloudflared` or a self-hosted runner) and `SONAR_TOKEN`.
- **Jenkins Pipeline**: [Jenkinsfile](file:///Users/mac/Desktop/safe-zone/Jenkinsfile) & [plugins.txt](file:///Users/mac/Desktop/safe-zone/jenkins/plugins.txt)
  - Added the `sonar` plugin to `jenkins/plugins.txt`.
  - Added Stage 4.5 (**`SonarQube Analysis & Quality Gate`**) right after `Automated Tests` and before `Package Artifacts` / `Deploy`, running `sonar-scanner-cli` against `http://host.docker.internal:9000` with `sonar.qualitygate.wait=true` using a Jenkins secret credential (`sonarqube-token`). If the Quality Gate fails, Jenkins aborts deployment automatically!

### Step 5: Real Issues Found by SonarQube & How We Fixed Them
When we ran our first live scan, **the Quality Gate FAILED** (proving enforcement works!). SonarQube detected **3 bugs**, **4 critical code smells**, **major/minor smells**, and **low test coverage (38.4% overall, 22.2% on new code)**. Here is what we fixed:

1. **Integer Overflow Bug (`java:S2184`)** in [FileStorageHelper.java](file:///Users/mac/Desktop/safe-zone/backend/media-service/src/main/java/com/buy01/mediaservice/util/FileStorageHelper.java):
   - Changed `2 * 1024 * 1024` to `2L * 1024 * 1024` so multiplication happens in `long` arithmetic.
2. **Regex Overhead (`java:S5361`, Critical)** in [FileStorageHelper.java](file:///Users/mac/Desktop/safe-zone/backend/media-service/src/main/java/com/buy01/mediaservice/util/FileStorageHelper.java):
   - Replaced `.replaceAll("\\.\\.", "_")` with `.replace("..", "_")`.
3. **Duplicated `"error"` String Literals (`java:S1192`, Critical ×3)** in `GlobalExceptionHandler.java` across `media-service`, `product-service`, and `user-service`:
   - Extracted `private static final String ERROR_KEY = "error";`.
4. **Duplicate CSS Property Bug (`css:S4656`) & Duplicate Selectors (`css:S4666`)** in [product-detail.component.css](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/product-detail/product-detail.component.css):
   - Removed the overridden `font-size: 1rem;` and merged duplicate `.back-link` / `.back-link:hover` blocks.
5. **Missing Table Caption Accessibility Bug (`Web:TableWithoutCaptionCheck`)** in [seller-dashboard.component.html](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/seller-dashboard/seller-dashboard.component.html):
   - Added `<caption class="sr-only">Seller product inventory table</caption>` with screen-reader styling in [seller-dashboard.component.css](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/seller-dashboard/seller-dashboard.component.css).
6. **Code Smells**:
   - Removed unused `User` parameter from `buildAuthResponse` in [UserService.java](file:///Users/mac/Desktop/safe-zone/backend/user-service/src/main/java/com/buy01/userservice/service/UserService.java).
   - Cleaned up comment syntax flagged as commented-out code in [JwtAuthFilter.java](file:///Users/mac/Desktop/safe-zone/backend/api-gateway/src/main/java/com/buy01/gateway/filter/JwtAuthFilter.java).
   - Removed empty 0-byte `SecurityConfig.java` in `media-service` (`java:S1220`).
   - Replaced index-based `for` loops with `for (const file of Array.from(files))` (`typescript:S4138`) in [media-manager.component.ts](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/media-manager/media-manager.component.ts) and [seller-dashboard.component.ts](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/seller-dashboard/seller-dashboard.component.ts).
7. **Added Unit Tests to Boost Coverage**:
   - Added [JwtAuthFilterTest.java](file:///Users/mac/Desktop/safe-zone/backend/api-gateway/src/test/java/com/buy01/gateway/filter/JwtAuthFilterTest.java) and [CorsConfigTest.java](file:///Users/mac/Desktop/safe-zone/backend/api-gateway/src/test/java/com/buy01/gateway/config/CorsConfigTest.java).
   - Added `GlobalExceptionHandlerTest.java` for `user-service`, `product-service`, and `media-service`.
   - Added [media-manager.component.spec.ts](file:///Users/mac/Desktop/safe-zone/frontend/src/app/components/media-manager/media-manager.component.spec.ts).

After re-scanning, **all checks turned green**:
- **Quality Gate**: `PASSED`
- **Bugs**: `0` (Reliability Rating: `A`)
- **Vulnerabilities**: `0` (Security Rating: `A`)
- **Code Smells**: `0` (Maintainability Rating: `A`)
- **Security Hotspots**: `0`
- **Duplicated Lines**: `0.0%`
- **Overall Coverage**: `50.0%` (threshold ≥ 50%)
- **New Code Coverage**: `96.3%` (threshold ≥ 80%)

### Step 6: Mandatory Code Review & Approval Process
- **[.github/PULL_REQUEST_TEMPLATE.md](file:///Users/mac/Desktop/safe-zone/.github/PULL_REQUEST_TEMPLATE.md)**: Every Pull Request automatically includes a checklist requiring passing tests, a passing SafeZone Quality Gate, 0 vulnerabilities/bugs, 100% reviewed hotspots, and justification for any accepted findings before approval.
- **[.github/CODEOWNERS](file:///Users/mac/Desktop/safe-zone/.github/CODEOWNERS)**: Assigns mandatory code owners (`@AHMED-techNOP`) across backend, frontend, and CI/CD config so PRs require owner review.
- **GitHub Branch Protection (configure in GitHub UI)**: Go to **Settings → Branches → Add branch protection rule** for `main`, enable **Require a pull request before merging**, **Require approvals (≥ 1)**, **Require review from Code Owners**, and **Require status checks to pass before merging** (`Build, Test & SonarQube Quality Gate`).

---

## 3. Useful Commands Cheat Sheet

```bash
# Start SonarQube + PostgreSQL in Docker
docker compose -f sonarqube/docker-compose.sonarqube.yml up -d

# Run initial/idempotent SonarQube configuration (security, quality gate, profiles, token)
./sonarqube/configure-sonarqube.sh

# Run all backend + frontend tests and execute SonarQube scan with Quality Gate enforcement
./sonarqube/run-sonar-scan.sh

# Stop SonarQube containers (data is preserved in Docker volumes)
docker compose -f sonarqube/docker-compose.sonarqube.yml down
```

### Accessing the Dashboard
- **URL**: `http://localhost:9000`
- **Project**: `SafeZone - Buy01 E-Commerce Microservices` (`safe-zone-buy01`)
- **Admin Login**: `admin` / `SafeZoneAdmin!2026` (stored locally in `sonarqube/.env`)
- **CI Scanner User**: `safezone-ci` / `SafeZoneCI!2026` (project-scoped scan token in `sonarqube/.env`)
