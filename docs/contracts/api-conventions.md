# 前後端 API 契約

本檔案記錄**前端已經寫死、後端違反就會壞掉**的約定，依據是前端 `haruhipet_front` 的 `ApiService`、`QuerySuper`、`EditSuper`。

改動任一條之前，先確認前端對應程式碼會不會壞。

## 1. 模組 API 路徑慣例

前端 `EditSuper<T>`（`src/app/core/super/`）依模組名自動組出 API 路徑，每個業務模組的 Controller 都必須提供以下端點，缺一支對應功能就失效。列表查詢不走 REST，見 §5。

| 動作 | Method | 路徑 | 前端呼叫端 |
|---|---|---|---|
| 取得新增初始值 | GET | `/{module}/create` | `EditSuper.createData()` |
| 載入單筆 | GET | `/{module}/{pk}` | `EditSuper.loadData()` |
| 儲存（新增與修改共用） | POST | `/{module}/save` | `EditSuper.onSave()` |
| 刪除（僅 `admin`、`menu`） | POST | `/{module}/delete` | `EditSuper.onDelete()` |
| 停用／啟用（編輯頁有停用／啟用按鈕的模組） | POST | `/{module}/status` | `EditSuper.toggleStatus()` |

`{module}` 的值來自前端路由，**`@RequestMapping` 的值必須與前端路由逐字相同**，否則該模組所有 API 404。命名規則見前端 repo 的 [naming.md](../../../haruhipet_front/.claude/rules/naming.md)。

樣板見 `PetController.java`。

### 各端點的 Request / Response 細節

- **`GET /{module}/create`**：回傳帶預設值的空 Entity（不寫入 DB）。新增畫面的預設值由這支決定，前端不自己填。見 `PetSvc.createEntity()`。
- **`POST /{module}/save`**：Request body 是整個 Entity（前端 `form.getRawValue()`，新增時 `pk` 為空）。
  **Response 必須是存檔後的完整 Entity，且包含 `pk` 與該模組的標題欄位**——前端拿 `res.pk` 導頁到檢視模式，拿標題欄位更新分頁標題（`edit-super.ts` 的 `titleField`，預設 `'name'`，沒有 `name` 欄位的模組由前端覆寫，例如 `menu` 用 `label`）。回傳完整 Entity 即可，不需要加欄位或 `@Transient` getter；回傳 `void`、boolean，或缺標題欄位，分頁標題會顯示 `undefined`。
- **`POST /{module}/delete`**：Request body 是 pk 字串本身（不是 JSON 物件），對應 `@RequestBody String pk`。
  **Response 是純文字，不是 JSON**——前端用 `ApiService.postText()` 以 `responseType: 'text'` 接收（`edit-super.ts` 的 `onDelete()`）。回傳 JSON 物件會讓前端解析失敗。
- **`POST /{module}/status`**：Request body 是 `{pk, status, ver}`，`status` 為 `ACTIVE`／`INACTIVE`，`ver` 走樂觀鎖。
  **Response 必須包含存檔後的 `status` 與 `ver`**——前端以這兩個值更新表單（`edit-super.ts` 的 `toggleStatus()`），下一次存檔才帶得到新的 `ver`。回傳完整 Entity 即可。

## 2. 錯誤回應

### 格式：Problem Details（RFC 9457）

錯誤回應一律為 `application/problem+json`，由 `web/ApiExceptionHandler` 統一產生（含未預期例外的 500）；401 由 `SecurityConfig.unauthorizedEntryPoint()` 輸出相同格式；MVC 之外的錯誤（Filter 拋出等）由 `web/ProblemDetailErrorController`（`/error`）輸出相同格式：

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "身分證字數不正確",
  "instance": "/member/save",
  "errors": [{ "field": "identityNo", "message": "身分證字數不正確" }]
}
```

- `detail`：可直接顯示給使用者的中文訊息，所有錯誤都有（含 Spring 內建例外，由 `ApiExceptionHandler` 依 status 換成中文泛用文案）。
- `errors`：只在欄位驗證失敗時出現；`field` 為 Entity 欄位名，與前端 `formControlName` 相同；子表欄位為 `items[1].name` 形式，此時 `detail` 前綴「第 2 筆：」。

**需前端同步**：前端改為所有 status 都顯示 `detail`、依 `errors` 標示欄位。部署順序：前端先、後端後。

### Status 語意

前端照原文顯示 `detail`；讀不到 `detail`（連線失敗、非 Problem Details 回應）才用前端固定文案。status 決定的是語意，回錯 status 前端的後續行為就會錯（例如 401 要重新登入）。

| Status | 語意 | 泛用 `detail`（Svc 未給訊息時） |
|---|---|---|
| 400 | 請求內容有誤 | 請求內容有誤，請確認輸入資料 |
| 401 | 未登入／Token 失效 | 登入已逾期，請重新登入 |
| 403 | 沒有權限 | 沒有操作權限 |
| 404 | 查無資料或路徑 | 找不到資料或服務位置 |
| 409 | 樂觀鎖衝突 | 這筆資料已被其他人修改，請重新載入後再試 |
| 其他 4xx | 請求不合法（405、415 等） | 請求內容有誤，請確認輸入資料 |
| 5xx | 伺服器錯誤 | 伺服器發生錯誤，請聯絡系統管理員 |

### 後端要求

1. **驗證失敗回 400**，不要回 200 帶錯誤訊息——使用者會看到操作靜默成功。
2. **Svc 與驗證註解的訊息原文顯示給店家人員**，必須是使用者看得懂的中文，不放欄位名、類別名等技術用語。
3. **欄位格式**（必填、長度、格式）用驗證註解（`@NotBlank`、`@Size`、`@Pattern`，`message` 寫中文），Controller 參數加 `@Valid`。
4. **業務規則**（重複、被引用、狀態切換、跨欄位）在 Svc 檢查，拋 `ResponseStatusException(BAD_REQUEST, "…")`，reason 即 `detail`。
5. **DB 約束違反**（`DataIntegrityViolationException`）是最後一道防線，回 400、`detail` 為泛用文案；DB 例外訊息含表名、約束名，不可外洩。
6. **未登入／Token 失效回 401**，不要回 403。401 在前端語意是「重新登入」，403 是「這個帳號沒權限」。
7. **找不到資料**：要操作的那筆資料（request 的 `pk`）不存在回 404（「找不到此筆…」）；request 中參照的資料（如所選種類、毛孩）不存在回 400（「找不到所選…」）。
8. **查無資料**：`GET /{module}/{pk}` 查無資料回 404（`detail`：找不到此筆資料），前端 `EditSuper.loadData()` 收到 404 會關閉該分頁。
9. **樂觀鎖衝突回 409**，不要落到 500。由 `ApiExceptionHandler` 統一轉換 `OptimisticLockingFailureException`，各 Svc 不需自行處理。

## 3. 認證機制（HttpOnly Cookie + JWT）

- **Cookie 名稱 `haru-token`**，`HttpOnly` + `SameSite=Strict`，`path=/`，`maxAge=86400`（1 天），`secure` 由 `app.cookie.secure` 設定。見 `LoginSvc.login()`。
- **前端完全不碰 Token**：不讀、不存、不帶 `Authorization` header。
- **前端所有請求一律 `withCredentials: true`**（`ApiService` 五個方法 + `postText`），因此：
  - CORS **必須** `allowCredentials(true)`；
  - 允許的來源由 `app.cors.allowed-origins` 設定（環境變數 `CORS_ALLOWED_ORIGINS`，多個以逗號分隔，預設 `http://localhost:4200`）；**不能**用 `*`，空白或 `*` 啟動即失敗。新增部署網域時加入該環境變數。
- **登入端點**：`POST /login`（body `{account, password}`，成功回 `{ data: { name, loginDate, account, pk } }` 並以 `Set-Cookie` 發 token）、`GET /login/api/info`、`GET /login/logout`。`GET /login/api/info` 回 `{ data: { name, loginDate, account, pk } }`；未登入由 Spring Security 回 401，前端以 HTTP 狀態碼判斷登入，不看 body 的狀態欄位。`pk` 為登入者的 admin pk，不隨帳號改名而變，前端以此判斷「是不是在編輯自己」。`GET /login/logout` 回 200、以 `Set-Cookie` 清除 cookie（`AuthCookie.expired()`），無 body。
- **`JwtFilter` 掛在 Spring Security filter chain**（`SecurityConfig`），`POST /login` 與 `GET /login/logout` 不需登入（`SecurityConfig.PUBLIC_ENDPOINTS`），其餘路徑皆需登入。CSRF 檢查關閉，依賴 Cookie `SameSite=Strict`。
- **JWT 內容**：`adminname`、`account`、`adminpk`、`pwdfp`（登入當下密碼雜湊的摘要，`PasswordFingerprint`）、`logindate`、`iat`、`exp`。簽發只在 `POST /login`，之後不會更新。
- **每個請求除驗證簽章與期限外，還用 `adminpk` 查資料庫**（`JwtFilter`），以下任一情況回 401：
  - 查不到該管理員（帳號已刪除）；
  - 該管理員已停用（`status` 非 `ACTIVE`）；
  - `pwdfp` 與資料庫目前密碼雜湊的摘要不符（登入後密碼被改過）；
  - token 缺少任一欄位。缺 `adminpk` 或 `pwdfp` 的 token（此機制之前簽發的）一律視為無效，需重新登入。
- **登入已停用的帳號**：密碼正確時回 403「此帳號已停用，請聯絡系統管理員」；密碼錯誤仍回 401「帳號或密碼錯誤」。
- **401 的原因不區分**（過期、簽章無效、帳號已刪、已停用、密碼已改），前端一律清除登入狀態並導回登入頁。請求帶了 token 卻被拒絕時，回應同時以 `Set-Cookie` 清掉該 cookie（`AuthCookie.expired()`）。
- **受保護帳號**（`app.protected-account`，環境變數 `PROTECTED_ACCOUNT`，空白不啟用）：`/admin` 的存檔、改狀態、刪除在以下情況回 403 —— 登入者是受保護帳號（「示範帳號不可變更管理員資料」），或被變更的是受保護帳號（「示範帳號受保護，不可變更」）。登入者是受保護帳號時，`/menu` 的存檔、刪除也回 403（「示範帳號不可變更選單設定」）。查詢不受限。

## 4. 前端連線位置

| 環境 | 前端 `apiUrl` |
|---|---|
| 開發 | `http://localhost:6021` |
| 正式 | `/api`（由 Vercel 轉發到後端） |

後端 port（`application.properties` 的 `server.port`，容器預設值在 `Dockerfile`）若要改，需通知前端同步改 `src/environments/environment*.ts` 與前端 `Dockerfile` 的 `BACKEND_URL`。

## 5. GraphQL

### 與 REST 的分工

1. **寫入與單筆只走 REST**：§1 的模組端點照舊必須提供，新模組亦同。單筆載入、新增、修改、刪除、停用／啟用只走 REST。
2. **列表查詢只走 GraphQL**：查詢頁、開窗元件的列表一律後端分頁（見下方「列表查詢（分頁）」）；下拉選單、側邊選單、某日全部預約等需要整份資料的，提供不分頁的查詢（例：`speciesOptions`、`menuOptions`、`appointmentsOfDay`），子表與關聯的下一層以 `@BatchMapping` 整批查詢。不提供 `GET /{module}/list`。
3. **開放的查詢以 schema 為準**：`src/main/resources/graphql/*.graphqls`，本檔不另列。

### 列表查詢（分頁）

查詢頁與開窗用的列表查詢一律後端分頁，由共用引擎 `core/graphql/ListQuerySvc` 處理；前端 `QuerySuper`／`ListDialogBase` 依此組參數。共用的輸入型別在 `list.graphqls`，範例見 `pet.graphqls` 的 `pets`。

- **參數**：`keyword: String`、`includeInactive: Boolean! = false`、`filters: [ListFilter!]`、`sort: ListSort`、`page: Int!`、`size: Int!`。
- **回傳**：`{Module}Page { items, total }`，`total` 為符合篩選條件的總筆數。
- **處理順序**：先篩選、再排序、最後分頁；搜尋、停用篩選、排序都在後端，前端不另外過濾或排序。
- **`keyword`**：比對該模組標 `@Keyword` 的欄位，任一包含即符合，不分大小寫。
- **`includeInactive`**：為 `false` 時只列 `status = ACTIVE`；`status` 不是啟用／停用（`ActiveStatus`）的模組不套用，例如服務訂單。
- **`filters`**：`{ field, op, value, values }`，多個條件以「且」組合。`field` 為欄位路徑（如 `memberUid`、`member.name`），須為該模組標 `@Filterable` 的欄位。`op` 為 `EQ`、`NE`、`LIKE`（包含、不分大小寫）、`GT`、`GTE`、`LT`、`LTE`、`IN`（用 `values`）、`IS_NULL`、`IS_NOT_NULL`（不帶值），其餘用 `value`；值依欄位型別轉換（日期 `yyyy-MM-dd`）。
- **`sort`**：`{ field, direction }`，`field` 為欄位路徑，須為該模組標 `@Sortable` 的欄位；未給時用該模組的預設排序；排序欄位值相同時再依 `pk`（建立先後）排，方向與排序欄位相同。
- **`page`** 從 0 起算；**`size`** 介於 1～100。
- **400**：頁碼或筆數超出範圍、欄位不在白名單、缺少值、值無法轉換，`extensions.detail` 為中文。

### 端點與認證

- **`POST /graphql`**，body 為 `{ "query": "…", "variables": { … } }`。
- 認證與 §3 相同：同一顆 `haru-token` cookie、經過 `JwtFilter`，前端同樣 `withCredentials: true`。未登入／token 失效回 **HTTP 401 Problem Details**（§2 格式），不進入 GraphQL。
- GraphiQL（`/graphiql`）與 introspection 由環境變數 `GRAPHQL_DEV_TOOLS` 控制，預設關閉；正式環境不開。

### 錯誤回應

查詢中的錯誤回 **HTTP 200**，錯誤放在 `errors[]`，出錯的欄位在 `data` 中為 `null`，其餘欄位照常回傳。由 `web/GraphQlExceptionResolver` 統一產生：

```json
{
  "data": null,
  "errors": [{
    "message": "每頁筆數須介於 1～100",
    "path": ["pets"],
    "extensions": { "classification": "BAD_REQUEST", "status": 400, "detail": "每頁筆數須介於 1～100" }
  }]
}
```

- `extensions.status`、`extensions.detail` 與 §2 的 Problem Details 同語意：status 語意表、泛用 `detail` 文案、Svc 訊息原文顯示，皆依 §2。
- 5xx 的 `detail` 一律為泛用文案，不帶例外訊息。
- 查詢語法錯誤、欄位不存在等請求層錯誤由 GraphQL 引擎產生，沒有 `extensions.status`／`extensions.detail`。

前端由 Apollo 的 ErrorLink 交給 `ApiService.notifyGraphQlError()` 顯示 `extensions.detail`（前端 repo `core/services/graphql/apollo.config.ts`）。
