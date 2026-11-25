# Deploy catalog (VPS + Docker Compose + GitHub Actions)

Theo chuẩn `devops/standards/README.md`.

## Luồng CI/CD

```
push / merge PR vào sit ──► ci (cd backend && ./mvnw verify)
                 │ success
                 ▼
             deploy: build image ──► push GHCR ──► SSH vào VPS ──► deploy.sh <git-sha>
                                                       pull → up --wait → không healthy thì rollback tag cũ
```

- Image: `ghcr.io/duyhoangptit/vsp-catalog/backend:<sha>` (kèm `latest`), build từ `backend/Dockerfile`.
- Chỉ chạy app, dùng hạ tầng chung trên network `vinspeed-network`: `vinspeed-postgres` (DB `catalog`, Flyway
  tự migrate), `vinspeed-redis`, `vinspeed-rustfs` (S3 API, bucket `vsp-catalog` tự tạo). JWT kiểm tra qua JWKS
  của `identity-backend:8080`.
- Service khác gọi catalog qua `catalog-backend:8085` trên `vinspeed-network`.
- Log: JSON ra stdout (profile `container` bật sẵn trong image) → Alloy → Loki, label `service="backend"`,
  `project="catalog"`.
- Rollback thủ công: Actions → **deploy** → *Run workflow* → `tag` = SHA cũ (không build lại).

- **Nhánh `sit`:** chỉ push / merge vào `sit` mới deploy. `deploy.yml` chạy lại `ci.yml` (workflow_call) làm gate rồi mới build + deploy; `ci.yml` vẫn chạy cho nhánh mặc định và mọi PR (không deploy).

## 1. Chuẩn bị VPS (một lần)

```bash
mkdir -p <vinspeed>/catalog     # đặt đường dẫn tuyệt đối này vào GitHub variable DEPLOY_DIR
docker exec -it vinspeed-postgres psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" \
  -c "CREATE USER catalog WITH PASSWORD '<mật-khẩu>';" \
  -c "CREATE DATABASE catalog OWNER catalog;"
cd <vinspeed>/catalog
cp env.example .env
cp app.env.example app.env && chmod 600 app.env   # điền mật khẩu DB, Redis, khoá RustFS
```

`env.example` / `app.env.example` chỉ là mẫu trong repo: copy lên VPS một lần (workflow chỉ copy
`compose.yaml` và `deploy.sh`, không bao giờ đụng `.env` / `app.env`).

## 2. GitHub (Settings → Secrets and variables → Actions)

| Loại | Tên | Giá trị |
|---|---|---|
| Secret | `VPS_HOST`, `VPS_USER` | host + user deploy (thuộc group docker) |
| Secret | `VPS_SSH_KEY` | private key không passphrase (`ssh-keygen -t ed25519 -N ''`), public key trong `authorized_keys` |
| Secret | `VPS_KNOWN_HOSTS` | output `ssh-keyscan <vps>` |
| Secret | `VPS_PORT` | (tuỳ chọn) mặc định 22 |
| Variable | `DEPLOY_DIR` | ví dụ `/home/deploy/vinspeed/catalog` (mặc định `/opt/catalog`) |
| Variable | `APP_URL` | (tuỳ chọn) URL public, hiện trên environment |
| Environment | `vinspeed-uat` | tạo environment này (có thể bật required reviewers) |

## 3. Nginx trên host (TLS)

```nginx
location / { proxy_pass http://127.0.0.1:8185; proxy_set_header Host $host;
             proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for; proxy_set_header X-Forwarded-Proto $scheme; }
```

`/actuator` không public; Prometheus scrape `catalog-backend:8085/actuator/prometheus` qua `vinspeed-network`.

## Deploy local (chỉ service này)

```bash
./deploy/local/redeploy.sh   # build jar + build lại image + restart service "catalog" trong devops/compose.local.yaml
```
