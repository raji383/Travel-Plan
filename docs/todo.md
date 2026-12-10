# Project Evaluation Checklist

## Comprehension

- [ ] **Describe the microservices architecture implemented**
  - [ ] Have you clearly defined the boundaries for each microservice based on business domains?
  - [ ] Do your microservices align directly with specific business functions?
  - [ ] Are your microservices designed to operate independently of one another?
  - [ ] Can each microservice be deployed, updated, and scaled without affecting others?
  - [ ] Is your architecture designed to support the independent scalability of each microservice?
  - [ ] Does your system maintain functionality even when one or more services fail?
  - [ ] Is there an API Gateway in your architecture to manage incoming requests?
  - [ ] Can you track and trace a request across multiple services easily?
- [x] **Explain one of the Ansible playbooks**
  - [x] Did the student clearly explain the entire Ansible playbook?
- [ ] **Discuss the CI/CD pipeline setup**
  - [ ] Are there unit tests for each functionality, and are the tests running for each new PR?
  - [ ] Is the SonarQube report free from any errors or warnings that can break the CI/CD process?
- [x] **Detail the security measures implemented**
  - [x] Were comprehensive security measures like SSL/TLS, secret management, and the principle of least privilege correctly implemented?
- [ ] **Explain the database schema for PostgreSQL and Neo4j**
  - [ ] Did the data structure in PostgreSQL and Neo4j effectively support the application's requirements?

## Functional

- [x] **Verify the execution of Ansible playbooks**
  - [x] Did the Ansible playbooks execute without errors and configure the environment as intended?
  - [x] Were the playbooks able to handle re-running scenarios without causing disruptions or inconsistencies?
- [x] **Verify Docker and Ansible setup**
  - [x] Were Docker containers and Ansible playbooks set up correctly and functionally?
- [ ] **Test each microservice API**
  - [ ] Are all the microservices' APIs only accessible when logged in with an Admin profile?
  - [ ] Can the Admin perform CRUD operations (Create, Read, Update, Delete) for **Users**?
  - [ ] Can the Admin perform CRUD operations (Create, Read, Update, Delete) for **Travelers**?
  - [ ] Can the Admin perform CRUD operations (Create, Read, Update, Delete) for **Payment Methods**?
  - [ ] Is everything working as expected?
  - [ ] Are errors handled correctly?
- [ ] **Test Authentication and Authorization**
  - [ ] Was the authentication service robust, and did the role-based access control function correctly?
- [ ] **Simulate load on microservices**
  - [ ] Did the microservices demonstrate effective load balancing and failover under heavy traffic?
- [ ] **Validate CI/CD pipeline and code quality**
  - [ ] Did the CI/CD pipeline function correctly for build, test, and deployment processes, and were code quality standards maintained?
- [ ] **Assess code review and best practices**
  - [ ] Is the code consistent and well-structured?
  - [ ] Are all pull requests following naming conventions (e.g., Camel Case, Pascal Case), consistency, clarity, and descriptiveness?
- [ ] **Check SonarQube logs in recent pull requests**
  - [ ] Is the log free of warnings about unsupported or deprecated libraries?
  - [ ] Are the security vulnerabilities found by SonarQube resolved in the pull requests?

## Bonus

- [x] **Documentation Quality**
  - [x] Did the student provide clear documentation about the application and the database?
- [ ] **Kubernetes Incorporation**
  - [ ] Did the student incorporate Kubernetes alongside Ansible to enhance service management, orchestration, and load-balancing capabilities?
- [ ] **Additional Bonuses**
  - [ ] Did the student add any valuable bonuses, and do they work without any errors?

## Disaster Recovery Evidence

- **Backup timestamp:** `20261209T134853`
- **PostgreSQL dump:** Passed; SHA256 checksum matched.
- **Neo4j dumps:** `system.dump` and `neo4j.dump` passed SHA256 verification.
- **Neo4j restore test:** Both `system` and `neo4j` databases reached `online`
  in the isolated `travel-plan-neo4j-restore-test-20261209` volume.
- **PostgreSQL restore test:** The `users_db`, `travel_db`, `payment_db`,
  `travel_plan`, and `postgres` databases were present; public-table checks
  passed and six login roles were found.
- **Production safety:** PostgreSQL and Neo4j remained on
  `travel-plan_postgres_data` and `travel-plan_neo4j_data`; no volume was
  deleted or pruned.
- **Playbooks:** Backup, restore, recovery, and rollback playbooks pass
  Ansible syntax checks.
- **Documentation:** Complete backup, restore, rollback, safety, and checksum
  procedures are documented in [README.md](../readme.md) and
  [Ansible operations](./ansible.md).
