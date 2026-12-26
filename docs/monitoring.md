## Monitoring

Travel-Plan includes Loki, Grafana Alloy, Prometheus, and Grafana in both
Compose configurations. Their configuration files are under `monitoring/`.

## Services

| Service | Development address | Purpose |
|---|---|---|
| Prometheus | `127.0.0.1:9090` | Metrics scraping/storage |
| Grafana | `127.0.0.1:3000` | Dashboards and datasources |
| Loki | `127.0.0.1:3100` | Log storage |
| Alloy | Compose network port 12345 | Docker log collection |

## Prometheus

`monitoring/prometheus.yml` defines scrape targets. Spring services expose
Actuator health and Prometheus endpoints, while the target configuration
should be verified against the running Compose network.

## Loki and Alloy

Alloy reads Docker container output through the rootful Docker socket. Both
Compose files mount `/var/run/docker.sock` read-only at the same path inside
Alloy. No `DOCKER_SOCKET` variable is needed. Start the stack with `sudo docker`
on a VM where the current user does not have Docker access.

After changing the socket setup, recreate Alloy:

```sh
sudo docker compose -f compose.prod.yaml up -d --force-recreate alloy
```

Use `compose.dev.yaml` instead when applying the development stack.

## Grafana

Grafana credentials come from:

- `GRAFANA_USER`
- `GRAFANA_PASSWORD`

Provisioning files are in `monitoring/grafana/provisioning/`.

Grafana uses a persistent named volume in production Compose. Datasource
provisioning alone does not guarantee that useful dashboards or alerts exist.

## Application logs

Application services contain Logback configuration and log application,
trace, and span fields. Before production use:

- confirm sensitive values are redacted
- verify JWT, password, and provider-secret values never enter messages
- validate request/trace propagation through the API Gateway
- create service-health and error-rate dashboards
- configure operational alerts

## Compose commands

```sh
docker compose -f compose.dev.yaml config
docker compose -f compose.dev.yaml ps loki alloy prometheus grafana
docker compose -f compose.dev.yaml logs --tail=100 loki alloy prometheus grafana
```
