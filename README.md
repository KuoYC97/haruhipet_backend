# haruhipet_backend

HaruhiPet ERP（寵物美容／店務 ERP）後端。前端與線上 Demo 見 [KuoYC97/haruhipet_front](https://github.com/KuoYC97/haruhipet_front)。

## 技術棧

Spring Boot、Java 21、JPA（Hibernate）、PostgreSQL、GraphQL（查詢）、REST（寫入）、JWT（RSA，放 `HttpOnly` Cookie）。版本以 `pom.xml` 為準。

## 線上環境

Docker 容器部署在 Render（免費方案），資料庫為 Neon（PostgreSQL）。前端經 Vercel 把 `/api` 轉發到本服務。

Render 免費方案閒置後會休眠，由 UptimeRobot 定期呼叫 `/login/logout` 保持喚醒。該端點不查資料庫，Neon 在無人使用時仍可暫停。

## 本機執行

需求：Java 21、PostgreSQL。系統預設不是 Java 21 時，先設定 `JAVA_HOME`。

1. 建立資料庫與資料表。資料表結構見前端 repo 的 `docs/specs/{module}/{module}.dbml`。
2. 複製 `.env.example` 為 `.env`，填入資料庫連線資訊。
3. 產生 JWT 金鑰，會寫入 `.env`：

   ```bash
   ./mvnw -q compile
   java -cp target/classes io.github.kuoyc97.haruhipet.jwt.JwtKeyGenerator
   ```

4. 啟動：

   ```bash
   ./mvnw spring-boot:run
   ```

服務在 `http://localhost:6021`。前端本機開發預設連這個位址，並允許來源 `http://localhost:4200`。

要提交程式碼時，clone 後啟用一次 git hook：

```bash
git config core.hooksPath .githooks
```

## 環境變數

| 變數 | 必填 | 說明 |
|---|---|---|
| `DB_URL` | 是 | JDBC 連線字串，例如 `jdbc:postgresql://localhost:5432/haruhi`；Neon 需加 `?sslmode=require` |
| `DB_USERNAME`、`DB_PASSWORD` | 是 | 資料庫帳密 |
| `JWT_PRIVATE_KEY`、`JWT_PUBLIC_KEY` | 是 | RSA 金鑰（私鑰 PKCS#8、公鑰 X.509，皆 Base64），用 `JwtKeyGenerator` 產生 |
| `APP_COOKIE_SECURE` | 否 | 預設 `false`；HTTPS 環境（線上）必須設 `true`，否則瀏覽器不會保留登入 Cookie |
| `CORS_ALLOWED_ORIGINS` | 否 | 允許的前端來源，逗號分隔，預設 `http://localhost:4200`；不可為空或 `*` |
| `PROTECTED_ACCOUNT` | 否 | 受保護的管理員帳號：不能變更任何管理員與選單設定，也不能被變更。公開示範站設為示範帳號；空白不啟用 |
| `SHOW_SQL` | 否 | 設 `true` 印出 SQL |
| `GRAPHQL_DEV_TOOLS` | 否 | 設 `true` 開啟 `/graphiql` 與 introspection，線上不開 |
| `PORT` | 否 | 只在容器內生效，預設 6021 |

`.env` 不進版控。

## 容器

```bash
docker build -t haruhipet-backend .
docker run --rm -p 6021:6021 --env-file .env haruhipet-backend
```

容器內的 `localhost` 指容器自己。資料庫在本機時，`.env` 的 `DB_URL` 主機要改成 `host.docker.internal`（Docker Desktop）；或直接連遠端資料庫（如 Neon）。

建置時 Maven 依賴從 Google 的 Maven Central 鏡像下載（`maven-settings.xml`），避免共用雲端 IP 被 Maven Central 限流。

## 測試與 CI

```bash
./mvnw test
```

部分測試（`HaruhiApplicationTests` 與各模組 `*GraphQlQuery*Tests`）會連本機資料庫，需先完成「本機執行」的資料庫設定。

| 時機 | 檢查 | 設定 |
|---|---|---|
| commit | Spotless、Checkstyle | `.githooks/pre-commit` |
| 推送到 `main`、pull request | Spotless、Checkstyle、單元測試、SpotBugs | `.github/workflows/ci.yml` |

`pre-commit` 只在改到 `src/`、`pom.xml`、`config/` 時執行，檢查的是工作目錄當下的內容，讓格式問題不必等 CI 才發現；格式可用 `./mvnw spotless:apply` 修正。完整檢查由 CI 把關，Render 只部署通過 CI 的 commit。

連資料庫的測試因 CI 沒有資料庫而排除。

## 文件

- [前後端 API 契約](docs/contracts/api-conventions.md)
- [架構決策紀錄](docs/adr/)
