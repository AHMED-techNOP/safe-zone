# Pull Request Checklist

## Summary of Changes
<!-- Describe what this PR changes and why -->

## SonarQube Quality & Security Verification
- [ ] Code builds cleanly across all affected microservices (`mvn -f backend/pom.xml test` / `npm run test:ci`)
- [ ] SonarQube analysis passed the **SafeZone Quality Gate** (`sonar.qualitygate.wait=true`)
- [ ] **0 Blocker / Critical / Major Vulnerabilities** introduced
- [ ] **0 Bugs** and **Security Hotspots** 100% reviewed
- [ ] New code test coverage meets threshold (`>= 80%`)
- [ ] Duplicated code on new changes is `< 3%`
- [ ] All identified SonarQube issues are resolved or explicitly justified below

## Issue Justification (if any)
<!-- Explain any accepted/false-positive SonarQube findings -->

## Reviewer Sign-Off
- [ ] Approved by code owner after verifying SonarQube dashboard metrics

