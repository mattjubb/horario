# Compute Orchestrator

Java-based compute orchestration framework for OpenShift with three compute types:

- **Services** — long-lived workloads via Deployments (ReplicaSets)
- **Jobs** — scheduled short-lived workloads with DAG dependencies
- **Tasks** — on-demand flat IDs with distributed subtasks

Built on an annotation-driven async workflow engine and a pluggable key-value store.

## Modules

| Module | Purpose |
|--------|---------|
| `workflow-core` | `@Workflow`, `@State`, `@Event`, `@Transition` annotations |
| `workflow-runtime` | `WorkflowEngine` with `CompletableFuture` transitions |
| `kv-api` | Pluggable `KeyValueStore` (in-memory default) |
| `compute-model` | Definitions, instance records, key conventions |
| `ocp-client` | Shared Fabric8 OpenShift integration |
| `compute-workflows` | Service/job/task lifecycle workflows |
| `compute-scheduler` | Schedulers + YAML definition loader |
| `compute-control-plane` | HTTP API + bootstrap |
| `compute-runner` | Generic JAR/class runner image entrypoint |
| `compute-ui` | Web UI (3 tabs) |

## Build

Requires **Gradle 9.4+** if your system JDK is Java 26 (Gradle 8.x only supports running on JVM up to 23). The project still compiles with **Java 21** via toolchains.

```bash
./gradlew build
```

On Windows:

```powershell
.\gradlew.bat build
```

If the IDE reports a JVM mismatch, set **Gradle JVM** to JDK 21 or 23 in Gradle settings, or upgrade the wrapper (already on 9.4.0).

Fat JARs are produced at:

- `compute-control-plane/build/libs/compute-control-plane-1.0.0-SNAPSHOT.jar`
- `compute-runner/build/libs/compute-runner-1.0.0-SNAPSHOT.jar`

## Run locally

Without an OpenShift cluster (dry-run mode skips Fabric8 calls):

```bash
./gradlew build
export COMPUTE_DRY_RUN=true
export COMPUTE_DEFINITIONS_DIR=deploy/definitions
java -jar compute-control-plane/build/libs/compute-control-plane-1.0.0-SNAPSHOT.jar
```

Open http://localhost:8080 for the UI.

## Custom KV store

Implement `com.compute.kv.KeyValueStore` and register via:

- System property: `-Dcompute.kv.impl=com.example.MyStore`
- Or `META-INF/services/com.compute.kv.KeyValueStore`

## OpenShift deploy

1. Run `./gradlew build` (or `.\gradlew.bat build` on Windows), then build images from `deploy/Dockerfile.control-plane` and `deploy/Dockerfile.runner`
2. Apply manifests in `deploy/openshift/`
3. Mount workload JARs under `/workloads` on runner pods

## API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/api/v1/services` | List service instances |
| POST | `/api/v1/services/{id}/start` | Start service |
| POST | `/api/v1/services/{id}/stop` | Stop service |
| POST | `/api/v1/services/{id}/restart` | Restart service |
| GET | `/api/v1/jobs` | List job instances |
| POST | `/api/v1/jobs/{id}/trigger` | Trigger job run |
| GET | `/api/v1/tasks` | List tasks |
| POST | `/api/v1/tasks` | Submit task with subtasks |

Path IDs use folder structure, e.g. `/rates/swaps/pricer`.
