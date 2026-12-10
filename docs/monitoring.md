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

Alloy reads Docker container output through the Docker socket and forwards it
to Loki. The development Compose bind mount supports a configurable Docker
socket, but production Compose currently uses
`/var/run/docker.sock:/var/run/docker.sock:ro`.

For a Rootless Docker host, verify that the configured socket belongs to the
deployment user and that Alloy has read access.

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