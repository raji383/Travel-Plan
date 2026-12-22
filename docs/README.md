# Documentation

Use this index to navigate the Travel-Plan documentation.

```mermaid
flowchart TD
    Start["Start here"] --> Overview["Project overview"]
    Start --> Setup["Local development"]
    Start --> Architecture["Architecture"]
    Overview --> API["API reference"]
    Setup --> Deploy["Deployment"]
    Architecture --> Deploy
    Deploy --> Jenkins["Jenkins"]
    Deploy --> Ansible["Ansible"]
    Deploy --> Monitoring["Monitoring"]
```

## Getting started

| Document | Purpose |
|---|---|
| [Project overview](travelapp.md) | Features, roles, routes, and current limitations |
| [Local development](development.md) | Environment, Docker, frontend, and backend setup |
| [Architecture](architecture.md) | Components, data ownership, and request flow |
| [API reference](api.md) | Authentication and endpoint reference |
| [Payment module](payment.md) | Frontend and backend payment gateway scope, flow, and privileges |

## Operations

- [Deployment](deployment.md)
- [Jenkins CI/CD](jenkins.md)
- [Ansible automation](ansible.md)
- [Monitoring](monitoring.md)

## Domain and evaluation

- [User service](user-service.md)
- [Project roadmap](project-roadmap.md)
- [Evaluation checklist](todo.md)
