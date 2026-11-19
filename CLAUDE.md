# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

HaruhiPet ERP 後端（寵物美容/店務 ERP）。Spring Boot 4.0.2 + Java 21 + JPA/PostgreSQL + Redis，容器化以 jib 建置（port 6021），依賴版本見 `pom.xml`（唯一事實來源，不另外謄寫）。

前端為 Angular 19 Standalone（獨立 repo `haruhipet_erp_front`，本機路徑 `../haruhipet_erp_front/haruhipet_angular`），透過 HttpOnly Cookie + JWT 溝通。**前後端 API 契約見 `docs/contracts/api-conventions.md`——動 Controller 前必讀**，那份記錄的是前端已經寫死、後端違反就會壞掉的約定。

## 索引

| 主題 | 位置 |
|---|---|
| 前後端 API 契約（路徑慣例／status 語意／認證機制） | `docs/contracts/api-conventions.md` |
| 後端待辦清單（技術債與已知缺口） | `docs/backend-todo.md` |
| Entity 標準欄位慣例（`ver` / `createtime` / `updatetime`） | `docs/adr/0002-entity-ver-updatetime-convention.md` |
| **全鏈路命名規則**（DB 表／package／`@RequestMapping` 如何對齊前端） | 前端 repo `.claude/rules/naming.md`（唯一權威來源，本 repo 不複製）；決策脈絡見同 repo `docs/adr/0003-naming-convention.md` |
| **資料表結構**（目標設計，建表依據） | 前端 repo `docs/specs/{module}/{module}.dbml`，每模組一份、子表與主表同檔（唯一權威來源，本 repo 不複製） |
| 業務詞彙表 | 前端 repo `CONTEXT.md`（唯一權威來源，本 repo 不複製） |
| 模組規格書（含 E 區塊後端 API 契約） | 前端 repo `docs/specs/{module}/{module}.md` |
| Commit Message 慣例 | `/conventional-commits` skill（不在專案文件內重複記錄） |

**跨 repo 文件的三份 SSOT 為什麼放前端**：命名規則、各模組 `{module}.dbml`、業務詞彙表的維護者是前端 session（規格討論在那裡進行、新模組定案時擴充），後端是讀者。文件靠近維護者，讀者跨 repo 唯讀即可。詳見前端 repo `docs/adr/0004-cross-repo-doc-ownership.md`。

上表的前端相對路徑假設兩個 repo 並列在同一個父目錄下（`haruhipet_ERP/haruhipet_erp_backend` 與 `haruhipet_ERP/haruhipet_erp_front`）。若讀不到，直接問使用者前端 repo 位置，不要猜測內容。

## 程式碼結構

```
src/main/java/com/example/haruhi/
├── HaruhiApplication.java      # 進入點
├── {module}/                   # 業務模組，一個模組一個資料夾
│   ├── XxxController.java      # @RestController + @RequestMapping("/{module}")
│   ├── XxxEntity.java          # JPA Entity
│   ├── XxxRepository.java      # Spring Data JPA
│   ├── XxxSvc.java             # 商業邏輯（命名為 Svc，非 Service）
│   ├── quote/                  # 子表 Entity 與唯讀查詢投影 Entity
│   ├── XxxBase.java            # （有 GraphQL 列表的模組）欄位對應與白名單標註，XxxEntity 與 XxxQry 共用
│   ├── XxxQry.java             # （有 GraphQL 列表的模組）列表用的唯讀 Entity，含 @ManyToOne 關聯
│   └── XxxGraphQlController.java  # （有 GraphQL 列表的模組）@QueryMapping 呼叫 ListQuerySvc
├── login/ jwt/ filter/         # 認證：LoginController、JwtSvc、JwtFilter
├── core/graphql/               # 共用 GraphQL 列表引擎 ListQuerySvc、@Keyword／@Filterable／@Sortable
└── redis/ web/                 # Redis、SecurityConfig（CORS + 認證規則）、ApiExceptionHandler、GraphQlExceptionResolver

src/main/resources/graphql/     # GraphQL schema：共用的 list.graphqls，加上一個模組一份 {module}.graphqls
```

- 一個業務模組固定四件一組（Controller / Entity / Repository / Svc），新模組照此建立。Controller 直接收發 Entity；需隱藏欄位或 API 與資料表欄位分歧時，才替該模組加 DTO。
- Service 類別命名用 `Svc` 後綴（`PetSvc`），不用 `Service`——`Service` 這個字在本專案指業務上的「服務項目」（基本服務/加價服務），已被佔用。
- `quote/` 放兩種東西：跟著主表存檔的子表 Entity（`ItemEntity`、`EmrMemberEntity`），與唯讀查詢投影（`pet/quote/*DependEntity`）。兩者都不套用 ADR 0002 的主表標準欄位規則。
- GraphQL 與 REST 的分工見 `docs/contracts/api-conventions.md` §5。GraphQL 列表：欄位對應寫在 `XxxBase`（`@MappedSuperclass`），`XxxEntity`（REST）與 `XxxQry`（`@Immutable`，GraphQL 列表）都繼承它；可搜尋、篩選、排序的欄位以 `@Keyword`／`@Filterable`／`@Sortable` 標註；`XxxQry` 的 `@ManyToOne` 設為 LAZY，由 `ListQuerySvc` 以 LEFT JOIN FETCH 一次取齊；子表與關聯的下一層以 `@BatchMapping` 對整頁一次查詢（樣板為 `AppointmentGraphQlController`）；GraphQL 型別直接對應 `XxxQry` 與 `quote/*DependEntity`。
- Entity 類別名在整個應用內必須唯一（Hibernate 以類別名當 entity name，不看 package），同名會讓啟動失敗；子表類別名加模組前綴（`BasicsvcPriceEntity`、`ExtrasvcPriceEntity`）。

## 指令

- 建置：`./mvnw clean compile`
- 測試：`./mvnw test`（單元測試：各模組 `XxxSvcTest` 測業務規則、`XxxEntityValidationTest` 測欄位驗證註解，錯誤回應格式見 `web/ApiExceptionHandlerTest`；`HaruhiApplicationTests` 會連本機 DB 載入整個 context，可抓到 Entity 對應錯誤與 GraphQL schema 未對應的欄位；`PetGraphQlQueryCountTests`、`SvcorderGraphQlQueryTests`、`AppointmentGraphQlQueryTests`、`SpeciesGraphQlQueryTests`、`StyleGraphQlQueryTests`、`MenuGraphQlQueryTests` 連本機 DB 驗證共用列表引擎與 @BatchMapping（SQL 次數、排序、篩選運算子、分頁），單獨執行：`./mvnw test -Dtest=PetGraphQlQueryCountTests,SvcorderGraphQlQueryTests,AppointmentGraphQlQueryTests,SpeciesGraphQlQueryTests,StyleGraphQlQueryTests,MenuGraphQlQueryTests`）
- 啟動：`./mvnw spring-boot:run`
- CI（`.gitlab-ci.yml`）：
  - `unit-test`：每次 pipeline 都跑 `spotless:check`、`checkstyle:check`、`test`、`spotbugs:check`，測試排除連 DB 的 `HaruhiApplicationTests`、`PetGraphQlQueryCountTests`、`SvcorderGraphQlQueryTests`、`AppointmentGraphQlQueryTests`、`SpeciesGraphQlQueryTests`、`StyleGraphQlQueryTests`、`MenuGraphQlQueryTests`
  - `harui-backend`：只在 `*-Beta` tag 觸發，`test` stage 通過後跑 `jib:build` 推 image

## 工具範圍

- **前端邊界**（前端 repo `docs/adr/0004-cross-repo-doc-ownership.md`）：
  - **讀**：鼓勵查閱前端程式碼核對實際行為（尤其 `core/super/`、`core/services/api/`）——不確定就去讀，不猜測。
  - **寫**：僅前端 `docs/frontend-todo.md` 可新增、修改、刪除條目（記錄規則見該檔案開頭）；其餘前端檔案一律不動。
  - **止**：需要前端配合的改動（例如改 `@RequestMapping` 路徑）記進該檔即結束，不自行修補，並告知使用者；修改由前端 session 處理。
- **需同步部署的改動**：改動 API 路徑、response 格式、status code 語意時，必須明講「這會讓前端在部署空窗期壞掉」，不要當成一般改動默默做掉。
- **指令執行**：`./mvnw` 相關指令可直接執行；刪除檔案、DB migration 等破壞性操作需先說明再確認。`git push` 一律不由 AI 執行，見 `/conventional-commits` skill 的 Push 規則。
- **機密資訊**：DB 帳密與 JWT 金鑰在專案根目錄的 `.env`（不進版控，欄位見 `.env.example`），以及專案根目錄的 `gcp_deploy_key`（不進版控）——**不將實際值輸出到對話、log 或其他檔案**，指令輸出一律遮蔽值，`git diff`／`git show` 涉及舊版 `application.properties` 時同樣適用。舊值仍在 git 歷史中，見 `docs/backend-todo.md`。

## 衝突處理

`docs/contracts/`、前端 repo 的 `{module}.dbml`／規格書、本機現有程式碼、使用者對話中的口頭指示，任兩者出現衝突時，直接詢問使用者，不預設優先權、不自行判斷取捨。
