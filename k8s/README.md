# Kubernetes Local Deployment (Part 38 — Optional Stretch)

## Scope
This is a **local-dev-only** stretch goal on top of the required Docker Compose setup (Part 37).
Not included, and intentionally out of scope: autoscaling, multi-node clusters,
cloud-specific Ingress controllers, cert-manager/TLS. Access is via `kubectl port-forward`
only — no Ingress — since setting one up adds complexity disproportionate to a local
single-developer stretch goal.

Cluster tool: **kind** (Kubernetes in Docker) — no hypervisor needed on Windows, runs
directly on top of Docker Desktop.

---

## Prerequisites
- Docker Desktop running
- `kind` installed
- `kubectl` installed

---

## 1. Create the cluster

```bash
kind create cluster --name aiworkspace
```

## 2. Build the three images locally

Run from repo root:

```bash
docker build -t aiworkspace-backend:local ./aiworkspace
docker build -t aiworkspace-ai-service:local ./ai-service
docker build -t aiworkspace-frontend:local ./frontend
```

## 3. Load the images into the kind cluster

kind can't see your local Docker images by default — this step pushes them in:

```bash
kind load docker-image aiworkspace-backend:local --name aiworkspace
kind load docker-image aiworkspace-ai-service:local --name aiworkspace
kind load docker-image aiworkspace-frontend:local --name aiworkspace
```

## 4. Create the namespace first

```bash
kubectl apply -f k8s/00-namespace.yaml
```

## 5. Create the Secret (values never committed)

Fill in real values in `k8s/secrets/.env` first (see main project notes for where
each value comes from), then:

```bash
kubectl create secret generic aiworkspace-secrets \
  --namespace=aiworkspace \
  --from-env-file=k8s/secrets/.env
```

## 6. Apply everything else

```bash
kubectl apply -f k8s/01-configmap.yaml
kubectl apply -f k8s/03-postgres.yaml
kubectl apply -f k8s/04-redis.yaml
kubectl apply -f k8s/05-minio.yaml
kubectl apply -f k8s/06-qdrant.yaml
kubectl apply -f k8s/07-backend.yaml
kubectl apply -f k8s/08-ai-service.yaml
kubectl apply -f k8s/09-frontend.yaml
```

## 7. Watch pods come up

```bash
kubectl get pods -n aiworkspace -w
```

Wait until all show `Running` and `1/1` (or `2/2` etc.) under `READY`. Backend and
ai-service will take longest since their readiness probes wait for DB/Qdrant
connectivity — this is expected and correct behavior (traffic isn't routed to them
until they're actually ready).

If a pod is stuck, check:

```bash
kubectl describe pod <pod-name> -n aiworkspace
kubectl logs <pod-name> -n aiworkspace
```

## 8. Access locally via port-forward

Open a separate terminal per service you want to reach:

```bash
kubectl port-forward -n aiworkspace svc/backend 8080:8080
kubectl port-forward -n aiworkspace svc/ai-service 8000:8000
kubectl port-forward -n aiworkspace svc/frontend 8081:80
kubectl port-forward -n aiworkspace svc/minio 9001:9001
```

(Frontend mapped to host `8081` to avoid clashing with backend's `8080`.)

## 9. Verify

```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8000/health
```

Both should return healthy JSON. Open `http://localhost:8081` in a browser for the
frontend, and run a basic query end-to-end through the UI to confirm backend →
ai-service → Qdrant/Gemini connectivity works the same as it does under Compose.

---

## Teardown

Stop port-forward terminals (Ctrl+C), then:

```bash
kubectl delete namespace aiworkspace
kind delete cluster --name aiworkspace
```

This removes all pods, services, PVCs (and their data), and the entire simulated
cluster — a clean slate for the next run.