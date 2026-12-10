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
to Loki. Both Compose files mount the host socket at `/var/run/docker.sock`
inside Alloy. The host-side path is selected in this order:

1. `DOCKER_SOCKET`, if set in the project `.env` file.
2. `$XDG_RUNTIME_DIR/docker.sock`, when `XDG_RUNTIME_DIR` is set (the usual
   Rootless Docker socket).
3. `/var/run/docker.sock` otherwise (the usual system Docker socket).

You normally do not need to change the Compose file when moving between
machines. If the automatic path does not match the active engine, set the
host's socket path in the project-root `.env` file. For example:

```dotenv
DOCKER_SOCKET=/run/user/1000/docker.sock
```

Find the Docker Engine endpoint for the active context with:

```sh
docker context inspect "$(docker context show)" \
  --format '{{.Endpoints.docker.Host}}'
```

The command prints a value such as `unix:///var/run/docker.sock` or
`unix:///run/user/1000/docker.sock`. For `DOCKER_SOCKET`, use the filesystem
path after `unix://`.

For Rootless Docker, check the usual socket directly:

```sh
printf '%s\n' "$XDG_RUNTIME_DIR"
ls -l "$XDG_RUNTIME_DIR/docker.sock"
```

For Podman, start its user socket and ask Podman for the socket path:

```sh
systemctl --user enable --now podman.socket
podman info --format '{{.Host.RemoteSocket.Path}}'
```

Set the reported path as `DOCKER_SOCKET` in `.env`. A rootless Podman socket
is commonly `$XDG_RUNTIME_DIR/podman/podman.sock`; a system-level Podman socket
is commonly `/run/podman/podman.sock`. Make sure the socket is accessible to
the user running Compose and that the engine provides the Docker-compatible
API Alloy needs.

After changing `.env`, recreate Alloy so the bind mount is updated:

```sh
docker compose -f compose.prod.yaml up -d --force-recreate alloy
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
