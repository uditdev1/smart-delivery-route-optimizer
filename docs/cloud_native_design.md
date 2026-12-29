# Cloud-native design

## Layers and responsibilities

| Layer | Class / file | Responsibility |
|---|---|---|
| Web UI | `src/main/resources/web/*` | Shows data summary, controls, KPI comparison, plan and unplanned orders. Talks to the API only. |
| API | `WebServer`, `ApiMapper`, `Json` | Receives HTTP requests, checks control values (HTTP 400 for bad input), returns JSON. No business logic. |
| Application logic | `DeliveryService` | One entry point: load data, validate, run optimization, calculate KPIs. |
| Optimization module | `RoutePlanner`, `KpiCalculator` | The heuristic and the KPI formulas. Pure Java, can be tested without the web layer. |
| Data | `DataLoader`, `data/*.csv` | Reads CSV files from the folder named by `DATA_DIR`. |

## API

| Method and path | Purpose |
|---|---|
| `GET /health` | Liveness check for the container (`{"status":"UP"}`) |
| `GET /api/summary` | Data counts, validation messages, baseline KPIs |
| `GET /api/optimize?speed=&localHop=&maxDays=&priority=&multiDrop=&allowLarger=` | Runs the planner and returns KPIs, trips and unplanned orders |

## Containerisation
`Dockerfile` uses two stages. Stage 1 builds the jar with Maven and runs the tests. Stage 2 is a small Java runtime image with only the jar and the data. The container runs as a normal user. An orchestrator can probe `/health`.

Build and run:

    docker build -t smart-delivery .
    docker run -p 8080:8080 smart-delivery

## Configuration (environment variables)
| Variable | Default | Meaning |
|---|---|---|
| `PORT` | 8080 | HTTP port |
| `DATA_DIR` | `data` | Folder that holds the three CSV files |

## Scalability notes
- **Stateless service:** nothing is stored between requests, so several copies can run behind a load balancer.
- **Resource limits:** the full 1,800-order run takes well under a second and needs little memory. Limits (for example 1 CPU, 512 MB) are set in `docker-compose.yml`.
- **Data storage:** CSV files are enough for a prototype. For production, move them to a database or object storage and pass the location by configuration.
- **Health checks:** `/health` lets Kubernetes or a cloud service restart a failed container.
- **Note:** the Dockerfile follows standard practice but was not run inside this project's build environment (no Docker there). Run the two commands above on your machine to confirm.
