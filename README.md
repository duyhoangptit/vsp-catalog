# vsp-catalog-service

Service quản lý **master data dùng chung** của hệ thống VSP: params cho dropdown, lịch làm việc và ngày nghỉ lễ, dữ liệu
tham chiếu (quốc gia, tiền tệ, ngân hàng, đơn vị hành chính) và cấu hình hệ thống.

- Thiết kế: [docs/superpowers/specs/2026-11-22-catalog-service-design.md](docs/superpowers/specs/2026-11-22-catalog-service-design.md)
- Stack: Spring Boot 4.1 / Java 21 / Spring Modulith (cùng khung `vsp-notification-platform`), PostgreSQL 17, Redis 7
  (Redisson), Caffeine, RustFS (S3). **Không dùng Kafka.**

## Module

| Module | Bảng | Ghi chú |
|---|---|---|
| `lookup` | `lookup_type`, `lookup_value` | Mỗi dropdown là một type. `parent_id` cho dropdown phụ thuộc, `attributes` JSONB, hiệu lực theo ngày |
| `calendar` | `working_calendar`, `holiday`, `working_day_override` | Chuyển từ `docs/catalog_ddl_mysql84.sql` sang PostgreSQL (bỏ COT) |
| `reference` | `country`, `currency`, `bank`, `admin_unit` | Type cố định `COUNTRY`, `CURRENCY`, `BANK`, `PROVINCE`, `WARD`; logo ngân hàng lưu trên RustFS |
| `setting` | `app_setting` | key/value có kiểu; `is_public` = ai cũng đọc được |
| `catalog` | – | API dropdown chung `GET /api/v1/catalog/items?types=…`, có ETag/304 |
| `clock` | `system_clock_change` | Giờ hệ thống dùng chung cho mọi service VSP (chỉ ở môi trường không phải production) |
| `importer` | `import_job` | Import CSV: file gốc lưu RustFS, áp dụng all-or-nothing |
| `shared` | – | Lỗi RFC 9457, cache 2 tầng, security JWT, storage, SPI |

**Luồng đọc:** Caffeine (L1, theo replica) → Redis (L2, JSON snapshot) → PostgreSQL. Khi ghi: commit DB rồi mới xoá key
Redis, phát xoá L1 qua Redis pub/sub `catalog:cache-invalidation`, và xoá Redis thêm một lần sau 2 giây. Nếu Redis chết,
service vẫn chạy (health `DEGRADED`, HTTP 200) và độ trễ dữ liệu giới hạn bởi TTL của L1 (`catalog.cache.local-ttl`, 10 phút).

## API chính

```text
GET  /api/v1/catalog/types
GET  /api/v1/catalog/items?types=GENDER,BANK,PROVINCE[&parent_code=01][&lang=en][&include_inactive=true][&date=2027-01-01]
GET  /api/v1/calendars/{code}/days/{date} | /today
GET  /api/v1/calendars/{code}/next-working-day?from=&n=1[&include_start=true]   (+ /previous-working-day)
GET  /api/v1/calendars/{code}/working-days?from=&to=                           (đếm cả 2 đầu)
GET  /api/v1/calendars/{code}/holidays?year=
GET  /api/v1/countries | /currencies | /banks | /banks/{code} | /banks/by-bin/{bin} | /banks/by-citad/{code}
GET  /api/v1/banks/{code}/logo                                                  (public, cho thẻ <img>)
GET  /api/v1/admin-units/provinces | /admin-units/provinces/{code}/wards
GET  /api/v1/settings[?prefix=] | /api/v1/settings/{key}
/api/v1/admin/**   CRUD cho mọi bảng (quyền catalog.<khu vực>.manage, xem bên dưới); PUT/DELETE gửi kèm version (409 nếu lệch)
POST /api/v1/admin/imports/{HOLIDAY|LOOKUP_VALUE|BANK|ADMIN_UNIT}   multipart "file" (CSV UTF-8, có header)
GET  /api/v1/admin/imports/targets                                    cột của từng loại import
```

Thứ tự xét một ngày: `working_day_override` → `holiday` → `work_days`. Ngày `HALF_DAY` vẫn là ngày làm việc, làm đến
`cutoff_time`.

## System clock (giờ hệ thống, chỉ ở môi trường không phải production)

Catalog quản lý tập trung việc "du hành thời gian" khi test cho **mọi service VSP**:

```text
GET    /api/v1/system-clock                     giờ hiện tại mà mọi service đang dùng (mode, now, real_now, ...)
PUT    /api/v1/admin/system-clock               {"mode":"FIXED","fixed_instant":"2027-12-31T17:00:00Z","note":"..."}
                                                {"mode":"OFFSET","offset":"P30D"}        (ISO-8601, ví dụ -PT2H)
DELETE /api/v1/admin/system-clock               quay về giờ thật (SYSTEM)
GET    /api/v1/admin/system-clock/history       lịch sử ai đổi, lúc nào
```

- Bật bằng `catalog.clock.override-enabled=true`, mặc định tắt và bật sẵn ở profile `local`. Bật ở profile `prod` thì
  app không khởi động. Khi tắt, PUT/DELETE trả 404.
- Trạng thái lưu ở PostgreSQL (`system_clock_change`). Catalog phát qua Redis: key `vsp:clock:override` (không có key
  nghĩa là SYSTEM) và topic `vsp:clock`, JSON dạng
  `{"mode","fixed_instant","offset","changed_by","changed_at"}`. Cứ 60 giây catalog đọc lại DB và ghi lại key Redis nếu
  bị mất.
- Service khác nghe theo, ví dụ `vsp-notification-platform` với `pnh.clock.override-enabled=true`. **Các service phải
  dùng chung một Redis.** Đổi giờ không lệch quá 10 năm so với giờ thật.

## Bảo mật

Service là resource server, nhận JWT ES256 do `identity-service` cấp và kiểm tra qua JWKS (`CATALOG_JWKS_URI`).
Claim `perms` được dùng nguyên giá trị làm quyền, `roles` thành `ROLE_x`. Các quyền đều thuộc application `catalog` trong
identity (migration `V202611231000__identity_seed_catalog_app.sql`):

| Quyền | Endpoint |
|---|---|
| `catalog.lookup.manage` | `/api/v1/admin/lookup-types/**` |
| `catalog.calendar.manage` | `/api/v1/admin/calendars/**`, `/holidays/**`, `/overrides/**` |
| `catalog.reference.manage` | `/api/v1/admin/countries|currencies|banks|admin-units/**` |
| `catalog.setting.view` | đọc setting không public qua `/api/v1/settings` |
| `catalog.setting.manage` | `/api/v1/admin/settings/**` |
| `catalog.import.execute` | `/api/v1/admin/imports/**`, kèm quyền manage của loại dữ liệu import (ví dụ HOLIDAY cần `catalog.calendar.manage`) |
| `catalog.clock.manage` | `/api/v1/admin/system-clock/**` |

Vai trò seed: `CATALOG_ADMIN` (toàn quyền, nhạy cảm), `CATALOG_EDITOR` (không có `setting.manage`, `clock.manage`),
`CATALOG_CLOCK_OPERATOR` (chỉ giờ hệ thống, cho QA). Các API đọc chỉ cần token hợp lệ, hoặc `CATALOG_READ_AUTHORITY`
nếu có đặt. Profile `local` tắt security (mọi request có đủ quyền); app không khởi động nếu tắt security ở profile `prod`.

## Chạy local

```bash
docker compose -f deploy/local/compose.yaml up -d          # Postgres :15433, Redis :16380, RustFS :19002 (console :19003)
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local    # http://localhost:8085, Swagger: /swagger-ui.html
curl -F "file=@../docs/samples/holiday_vn_2026_2035.csv;type=text/csv" localhost:8085/api/v1/admin/imports/HOLIDAY
```

Profile `local` nạp thêm `db/local/R__local_seed.sql`, gồm: 34 tỉnh/thành (mô hình 2 cấp), 19 ngân hàng (mã BIN), lookup
mẫu `GENDER`/`ID_DOC_TYPE`, setting mẫu, và **ngày nghỉ lễ 2026–2035 (166 dòng)**. Riêng quốc gia, tiền tệ (ISO) và lịch
`VN_BANKING_DEFAULT` nằm trong migration chính, nên môi trường nào cũng có.

**Dữ liệu ngày nghỉ test** được sinh bằng thuật toán âm lịch (UTC+7) và gồm:
- Tết Dương lịch 1/1.
- Tết Nguyên đán 5 ngày (30 Tết và mùng 1–4).
- Giỗ Tổ 10/3 âm lịch.
- 30/4, 1/5, 27/7.
- Quốc khánh 2 ngày (1/9 và 2/9).
- 24/11.

Lễ nào trùng Thứ 7 hoặc Chủ nhật thì có thêm ngày **nghỉ bù** vào ngày làm việc kế tiếp. Lịch Chính phủ công bố hằng năm
(hoán đổi ngày, kéo dài Tết, chọn 1/9 hay 3/9) có thể khác, nên mỗi năm cần chỉnh lại qua API admin hoặc import CSV.
**Mã tỉnh và mã BIN ngân hàng chỉ dùng cho demo; cần đối chiếu với danh sách chính thức trước khi đưa lên production.**

## Test

```bash
cd backend && ./mvnw verify     # unit + ArchUnit/Modulith (surefire *Test), integration *IT (Testcontainers Postgres 17 + Redis 7)
```

## Log, Docker, CI/CD (chuẩn `devops/standards`)

- Log: `backend/src/main/resources/logback-spring.xml` — profile `container` (image bật bằng `SPRING_PROFILES_INCLUDE=container`)
  = JSON logstash qua `StructuredLogEncoder` của Spring Boot (không dùng logstash-logback-encoder) cho Alloy → Loki; không có
  `container` (IDE, test) = text. Test: `LogbackConfigTest`.
- Image: `backend/Dockerfile` (build từ source, layered, non-root, HEALTHCHECK `/actuator/health/readiness`).
- CI/CD: `.github/workflows/ci.yml` (verify) → `deploy.yml` (GHCR → SSH VPS → `deploy/prod/deploy.sh`). Hướng dẫn:
  `deploy/prod/README.md`. Deploy local chỉ service này trong `devops/compose.local.yaml`: `./deploy/local/redeploy.sh`.
