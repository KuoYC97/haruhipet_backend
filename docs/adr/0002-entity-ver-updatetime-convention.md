# 主要業務 Entity 統一採用 pk + ver + updatetime 慣例

> 2026-09-08 從前端 repo `docs/adr/0002-entity-ver-updatetime-convention.md` 搬入。這條決策的執行者與未來修訂者都是後端（`@Version`、JPA Auditing 的實作選擇），前端無執行點。編號沿用不變，避免既有引用失效。搬移緣由見前端 repo `docs/adr/0004-cross-repo-doc-ownership.md`。

**背景**：核對後端 6 個主要業務 Entity（Admin/Member/Pet/Code/Basic/Extra）後發現 `ver`（樂觀鎖）與 `updatetime`（更新時間）分佈不一致——Pet、Code 的 `ver` 只是普通 Integer，沒有 `@Version`；Member、Extra、Code 缺 `updatetime` 欄位；且全後端沒有任何自動維護 `updatetime` 的機制（無 `@PrePersist`/`@PreUpdate`/Auditing），即使欄位存在也從未被賦值過。

**決定**：主要業務 Entity（有自己 Controller、對應前端 Query/Edit 頁面的模組）一律要有 `pk` + `ver`（`@Version` 真樂觀鎖）+ `updatetime`（自動維護，維護機制由後端決定）。子表（如 `EmrMemberEntity`、`ItemEntity`）與唯讀查詢投影用的 Entity（如 `pet/quote` 底下的 `*DependEntity`）不適用此慣例——沒有獨立 Controller/API，是跟著主表一起存檔或純唯讀查詢，套用同一套規則不成立。

**為什麼**：多帳號同時操作系統時，缺少樂觀鎖會讓後存檔的一方無聲覆蓋先存檔的修改（lost update），完全沒有錯誤提示；`updatetime` 若沒有自動維護機制，欄位存在也只是擺著好看，不能拿來判斷資料實際何時被改過。這條慣例往後新增主要業務 Entity（預約管理、服務訂單、儲值/票券等）時要沿用；現有 6 個 Entity 的缺口已記錄到 `docs/backend-todo.md`「資料表標準化」項。

---

**2026-09-03 修訂（全系統 DBML 定案時）**：標準欄位擴充為 `ver` + `createtime` + `updatetime`，並放寬子表的適用範圍。

- **主表**：`ver` + `createtime` + `updatetime` 三者皆備。
- **子表**：加 `createtime` + `updatetime`，**不加 `ver`**。
- **唯讀查詢投影 Entity**（`pet/quote` 底下的 `*DependEntity`）：不適用，它們不是獨立的表。

`ver` 維持排除子表的理由同原決定——子表跟著主表一起存檔，主表的樂觀鎖已涵蓋 lost update，子表加 `@Version` 也永遠不會觸發。但 `createtime`/`updatetime` 改為子表也要有：定價分級（`basicsvc_price`）這類子表被調整的時間點是實際會查的（「這個價格什麼時候調的」），主表的 `updatetime` 答不出是子表哪一列變動。

新增 `createtime` 的理由：成本幾乎為零（DB `default now()`、寫入後永不變動），但缺了它就答不出「這筆資料何時進來的」，對帳與報表都需要，事後補欄位只能回填假資料。
