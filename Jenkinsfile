pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '15', artifactNumToKeepStr: '10'))
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
    }

    parameters {
        choice(name: 'ENVIRONMENT', choices: ['dev', 'staging', 'production'], description: 'Deployment target environment')
        booleanParam(name: 'SKIP_TESTS', defaultValue: false, description: 'Skip running unit and integration tests (emergency only)')
        booleanParam(name: 'FORCE_DEPLOY', defaultValue: false, description: 'Force deployment even if non-critical checks warn')
        string(name: 'AGENT_LABEL', defaultValue: 'built-in', description: 'Jenkins node agent label for distributed builds')
    }

    triggers {
        pollSCM('H/5 * * * *')
    }

    environment {
        PROJECT_NAME = 'buy-01'
        DOCKER_COMPOSE_FILE = 'docker-compose.yml'
        COMPOSE_PROJECT_NAME = 'buy01'
        BACKEND_DIR = 'backend'
        FRONTEND_DIR = 'frontend'
        CHROME_BIN = '/usr/bin/chromium'
        SONAR_HOST_URL = 'http://host.docker.internal:9000'
        SONAR_PROJECT_KEY = 'safe-zone-buy01'
    }

    stages {
        // =================================================================
        // STAGE 1: Source Checkout & Verification
        // =================================================================
        stage('Checkout') {
            steps {
                echo "=========================================================="
                echo " [STAGE] Checking out repository..."
                echo " Environment: ${params.ENVIRONMENT}"
                echo " Build Number: ${env.BUILD_NUMBER}"
                echo "=========================================================="
                checkout scm
                sh 'git log -1 --pretty=format:"Commit: %h by %an - %s (%ci)"'
            }
        }

        // =================================================================
        // STAGE 2: Dependency Preparation (parallel)
        // =================================================================
        stage('Prepare Dependencies') {
            parallel {
                stage('Backend Dependencies') {
                    steps {
                        echo "Validating Maven dependencies across microservices..."
                        sh 'mvn -B dependency:resolve -Dsilent=true || true'
                    }
                }
                stage('Frontend Dependencies') {
                    steps {
                        echo "Installing Angular node modules..."
                        dir('frontend') {
                            sh 'npm ci --prefer-offline || npm install'
                        }
                    }
                }
            }
        }

        // =================================================================
        // STAGE 3: Build Backend Microservices (parallel)
        // =================================================================
        stage('Build Backend') {
            parallel {
                stage('Discovery Service') {
                    steps {
                        dir('backend/discovery-service') {
                            sh 'mvn clean compile -DskipTests'
                        }
                    }
                }
                stage('User Service') {
                    steps {
                        dir('backend/user-service') {
                            sh 'mvn clean compile -DskipTests'
                        }
                    }
                }
                stage('Product Service') {
                    steps {
                        dir('backend/product-service') {
                            sh 'mvn clean compile -DskipTests'
                        }
                    }
                }
                stage('Media Service') {
                    steps {
                        dir('backend/media-service') {
                            sh 'mvn clean compile -DskipTests'
                        }
                    }
                }
                stage('API Gateway') {
                    steps {
                        dir('backend/api-gateway') {
                            sh 'mvn clean compile -DskipTests'
                        }
                    }
                }
            }
        }

        // =================================================================
        // STAGE 4: Automated Testing - JUnit 5 & Jasmine/Karma (parallel)
        // =================================================================
        stage('Automated Tests') {
            when {
                expression { return !params.SKIP_TESTS }
            }
            parallel {
                stage('User Service Tests') {
                    steps {
                        dir('backend/user-service') {
                            sh 'mvn test'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'backend/user-service/target/surefire-reports/*.xml', allowEmptyResults: true
                        }
                    }
                }
                stage('Product Service Tests') {
                    steps {
                        dir('backend/product-service') {
                            sh 'mvn test'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'backend/product-service/target/surefire-reports/*.xml', allowEmptyResults: true
                        }
                    }
                }
                stage('Media Service Tests') {
                    steps {
                        dir('backend/media-service') {
                            sh 'mvn test'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'backend/media-service/target/surefire-reports/*.xml', allowEmptyResults: true
                        }
                    }
                }
                stage('Frontend Tests') {
                    steps {
                        dir('frontend') {
                            sh 'npm run test:ci || npx ng test --watch=false --browsers=ChromeHeadlessCustom'
                        }
                    }
                    post {
                        always {
                            junit testResults: 'frontend/test-results/*.xml', allowEmptyResults: true
                        }
                    }
                }
            }
        }

        // =================================================================
        // STAGE 4.5: Static Code Analysis & Quality Gate (SonarQube)
        // =================================================================
        stage('SonarQube Analysis & Quality Gate') {
            steps {
                echo "Running SonarQube static analysis and enforcing Quality Gate..."
                withCredentials([string(credentialsId: 'sonarqube-token', variable: 'SONAR_TOKEN')]) {
                    sh '''
                        LOMBOK_JAR=$(find "${HOME}/.m2/repository/org/projectlombok/lombok" -name "lombok-*.jar" ! -name "*-sources.jar" ! -name "*-javadoc.jar" 2>/dev/null | head -n 1 || true)
                        LOMBOK_OPT=""
                        M2_MOUNT=""
                        if [ -n "${LOMBOK_JAR}" ]; then
                          LOMBOK_REL="${LOMBOK_JAR#"${HOME}/.m2/"}"
                          M2_MOUNT="-v ${HOME}/.m2:/opt/m2:ro"
                          LOMBOK_OPT="-Dsonar.java.libraries=/opt/m2/${LOMBOK_REL}"
                        fi
                        docker run --rm \
                          --add-host=host.docker.internal:host-gateway \
                          -e SONAR_HOST_URL="${SONAR_HOST_URL}" \
                          -e SONAR_TOKEN="${SONAR_TOKEN}" \
                          -v "${WORKSPACE}:/usr/src" \
                          ${M2_MOUNT} \
                          sonarsource/sonar-scanner-cli:latest \
                          ${LOMBOK_OPT} \
                          -Dsonar.qualitygate.wait=true \
                          -Dsonar.qualitygate.timeout=300
                    '''
                }
            }
        }

        // =================================================================
        // STAGE 5: Package Artifacts (parallel)
        // =================================================================
        stage('Package Artifacts') {
            parallel {
                stage('Package Discovery') {
                    steps {
                        dir('backend/discovery-service') {
                            sh 'mvn package -DskipTests'
                        }
                    }
                }
                stage('Package Gateway') {
                    steps {
                        dir('backend/api-gateway') {
                            sh 'mvn package -DskipTests'
                        }
                    }
                }
                stage('Package User') {
                    steps {
                        dir('backend/user-service') {
                            sh 'mvn package -DskipTests'
                        }
                    }
                }
                stage('Package Product') {
                    steps {
                        dir('backend/product-service') {
                            sh 'mvn package -DskipTests'
                        }
                    }
                }
                stage('Package Media') {
                    steps {
                        dir('backend/media-service') {
                            sh 'mvn package -DskipTests'
                        }
                    }
                }
                stage('Build Frontend Dist') {
                    steps {
                        dir('frontend') {
                            sh 'npm run build || npx ng build --configuration=production'
                        }
                    }
                }
            }
        }

        // =================================================================
        // STAGE 6: Containerization (Docker Build & Tag Previous)
        // =================================================================
        stage('Docker Image Build') {
            steps {
                echo "Backing up currently running images for rollback safety..."
                script {
                    def services = ['api-gateway', 'user-service', 'product-service', 'media-service', 'discovery-service', 'frontend']
                    for (svc in services) {
                        sh "docker tag buy01-${svc}:latest buy01-${svc}:previous 2>/dev/null || true"
                        sh "docker tag buy-01-${svc}:latest buy-01-${svc}:previous 2>/dev/null || true"
                    }
                }
                echo "Building new Docker images via docker-compose..."
                sh 'docker-compose build'
            }
        }

        // =================================================================
        // STAGE 7: Deployment
        // =================================================================
        stage('Deploy') {
            steps {
                echo "Deploying application containers to ${params.ENVIRONMENT} environment..."
                sh '''
                    # Force remove any existing/orphaned containers to prevent name conflicts
                    docker rm -f buy01-discovery buy01-gateway buy01-user-service buy01-product-service buy01-media-service buy01-frontend buy01-mongodb buy01-zookeeper buy01-kafka 2>/dev/null || true
                    docker-compose down --remove-orphans || true
                    docker-compose up -d --force-recreate
                '''
            }
        }

        // =================================================================
        // STAGE 8: Health Verification & Automated Rollback
        // =================================================================
        stage('Health Verification') {
            steps {
                echo "Verifying health of all deployed microservices..."
                script {
                    try {
                        sh 'bash jenkins/scripts/health-check.sh'
                    } catch (Exception e) {
                        echo "=========================================================="
                        echo " [HEALTH CHECK FAILED] Initiating automatic rollback!"
                        echo "=========================================================="
                        sh 'bash jenkins/scripts/rollback.sh'
                        error("Deployment failed health checks. Successfully rolled back to previous version.")
                    }
                }
            }
        }
    }

    // =====================================================================
    // POST-EXECUTION ACTIONS & NOTIFICATIONS
    // =====================================================================
    post {
        always {
            echo "=========================================================="
            echo " Pipeline finished for build #${env.BUILD_NUMBER}"
            echo "=========================================================="
        }

        success {
            echo " [SUCCESS] Pipeline execution, tests, and deployment succeeded!"
            sh 'test -f jenkins/scripts/notify.sh && bash jenkins/scripts/notify.sh "SUCCESS" "DEPLOYMENT" "All services healthy on ${ENVIRONMENT}" || true'
            emailext (
                subject: "[SUCCESS] Buy-01 CI/CD Build #${env.BUILD_NUMBER}",
                body: """Build #${env.BUILD_NUMBER} finished successfully.
                    Environment: ${params.ENVIRONMENT}
                    Branch: ${env.GIT_BRANCH}
                    Console: ${env.BUILD_URL}
                    All microservices passed tests and health verification.""",
                recipientProviders: [developers(), requestor()]
            )
        }

        failure {
            echo " [FAILURE] Pipeline failed! Review stage logs above."
            sh 'test -f jenkins/scripts/notify.sh && bash jenkins/scripts/notify.sh "FAILURE" "PIPELINE" "Build or test failed at step. Check Jenkins logs." || true'
            emailext (
                subject: "[FAILED] Buy-01 CI/CD Build #${env.BUILD_NUMBER}",
                body: """Build #${env.BUILD_NUMBER} FAILED.
                    Environment: ${params.ENVIRONMENT}
                    Branch: ${env.GIT_BRANCH}
                    Console: ${env.BUILD_URL}
                    Please check the build console output for failure details.""",
                recipientProviders: [developers(), requestor()]
            )
        }

        unstable {
            echo " [UNSTABLE] Pipeline marked unstable (test failures)."
            sh 'test -f jenkins/scripts/notify.sh && bash jenkins/scripts/notify.sh "UNSTABLE" "TESTS" "Some tests failed but build completed." || true'
        }

        cleanup {
            echo " Archiving logs and cleaning temporary test state..."
            cleanWs deleteDirs: true, notFailBuild: true
        }
    }
}
