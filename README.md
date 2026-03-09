# Gatling Helm Chart — Local Kubernetes Deployment

## Prerequisites

| Tool | Install |
|------|---------|
| Docker | `brew install --cask docker` / [docs.docker.com](https://docs.docker.com/get-docker/) |
| kubectl | `brew install kubectl` |
| Helm 3 | `brew install helm` |
| Local cluster | **Pick one** below |

### Local Cluster Options

**Minikube** (recommended for beginners):
```bash
brew install minikube
minikube start --cpus=4 --memory=4096
```

**kind** (Kubernetes-in-Docker):
```bash
brew install kind
kind create cluster --name gatling
```

**k3d** (lightweight k3s in Docker):
```bash
brew install k3d
k3d cluster create gatling --agents 2
```

**Docker Desktop**: Enable Kubernetes in Docker Desktop → Settings → Kubernetes.

---

## Quick Start

```bash
# 1. Clone / copy the chart into your workspace
cd gatling-helm-chart

# 2. Edit the target URL in values.yaml (or pass --set)
#    Default target: http://target-service:8080

# 3. Install
helm install my-gatling ./gatling

# 4. Watch the job
kubectl get pods -w -l app.kubernetes.io/instance=my-gatling

# 5. Stream logs
kubectl logs -f job/my-gatling-gatling-run
```

---

## Configuration

All values live in `values.yaml`. Override via `--set` or a custom `-f my-values.yaml`.

### Key Parameters

| Parameter | Default | Description |
|-----------|---------|-------------|
| `image.repository` | `denvazh/gatling` | Gatling Docker image |
| `image.tag` | `3.10.3` | Image tag |
| `replicaCount` | `1` | Parallel runner pods |
| `simulation.className` | `simulations.BasicSimulation` | Scala class to run |
| `simulation.jvmOpts` | `-Xms512m -Xmx1g` | JVM memory settings |
| `resources.requests.cpu` | `500m` | CPU request per pod |
| `resources.limits.memory` | `2Gi` | Memory limit per pod |
| `results.enabled` | `true` | Persist HTML reports to PVC |
| `results.size` | `2Gi` | PVC size |
| `reportServer.enabled` | `false` | Serve HTML reports via nginx |
| `reportServer.service.nodePort` | `30080` | NodePort for report server |

### Examples

**Run with 5 parallel load generators:**
```bash
helm install my-gatling ./gatling --set replicaCount=5
```

**Use a custom simulation class:**
```bash
helm install my-gatling ./gatling \
  --set simulation.className=simulations.StressTest
```

**Enable the HTML report viewer:**
```bash
helm install my-gatling ./gatling --set reportServer.enabled=true
# Then open http://localhost:30080
```

**Override the target URL at runtime** (via JVM system property):
```bash
helm install my-gatling ./gatling \
  --set simulation.jvmOpts="-DbaseUrl=http://my-app:3000 -Xmx1g"
```
Then in your simulation:
```scala
val baseUrl = System.getProperty("baseUrl", "http://target-service:8080")
```

---

## Adding Your Own Simulations

### Option A: Drop `.scala` files in `simulations/`

Place your files in `gatling/simulations/` before running `helm install`.
They are automatically bundled into a ConfigMap and mounted into the container.

### Option B: Build a custom Docker image

```dockerfile
FROM denvazh/gatling:3.10.3
COPY my-simulations/ /opt/gatling/user-files/simulations/
COPY my-resources/   /opt/gatling/user-files/resources/
```
```bash
docker build -t my-gatling:latest .
# For minikube:
minikube image load my-gatling:latest
# For kind:
kind load docker-image my-gatling:latest --name gatling
```
Then:
```bash
helm install my-gatling ./gatling \
  --set image.repository=my-gatling \
  --set image.tag=latest \
  --set simulationConfigMap.enabled=false
```

---

## Viewing Results

### Copy results locally
```bash
POD=$(kubectl get pods -l job-name=my-gatling-gatling-run \
  -o jsonpath='{.items[0].metadata.name}')
kubectl cp $POD:/opt/gatling/results ./gatling-results
open ./gatling-results/*/index.html
```

### Serve results in-cluster
```bash
helm install my-gatling ./gatling --set reportServer.enabled=true
# Minikube:
minikube service my-gatling-gatling-report
# Others:
kubectl port-forward svc/my-gatling-gatling-report 8080:8080
open http://localhost:8080
```

---

## Re-running Tests

Helm hooks with `before-hook-creation` delete policy handle re-runs:
```bash
helm upgrade my-gatling ./gatling --set simulation.className=simulations.NewTest
```

Or delete and reinstall:
```bash
helm uninstall my-gatling
helm install my-gatling ./gatling
```

---

## Cleanup

```bash
helm uninstall my-gatling
# PVC is retained by default. To delete:
kubectl delete pvc my-gatling-gatling-results
```

---

## Troubleshooting

| Symptom | Fix |
|---------|-----|
| Pod stuck in `Pending` | Check resources: `kubectl describe pod <pod>` — cluster may lack CPU/memory |
| `ImagePullBackOff` | Verify image exists. For local images use `minikube image load` or `kind load docker-image` |
| Job shows `Error` | Check logs: `kubectl logs job/my-gatling-gatling-run` |
| No results in PVC | Ensure `results.enabled=true` and the simulation ran to completion |
| Can't reach report server | For minikube use `minikube service`, for others use `kubectl port-forward` |
# helmchart-gatling
# helmchart-gatling
