# 全鏈路命名統一：概念名 `{名稱}` 各層轉寫，底線代表子表

**背景**：同一個業務模組曾在資料表、後端 package、API 路徑與前端路由使用不同名稱，造成跨層搜尋困難及 API 404。

**決定**：每個業務模組有唯一的概念名 `{名稱}`（全小寫、無底線、無連字號），各層依下表轉寫，禁止同義詞替換或截斷。

| 層 | 規則 | 範例 |
|---|---|---|
| DB 主表 | `{名稱}` | `basicsvc` |
| DB 子表 | `{主表名}_{子概念}` | `basicsvc_price` |
| 後端 package | `{名稱}` | `basicsvc` |
| 後端 `@RequestMapping` | `/{名稱}` | `/basicsvc` |
| 前端路由 | `{名稱}/{頁面}` | `basicsvc/query` |
| 前端目錄 | `pages/{名稱}/{頁面}/` | `pages/basicsvc/query/` |
| 前端檔名 | `{名稱}{頁面}.component.ts` | `basicsvcquery.component.ts` |
| 前端型別 | 首字母大寫＋`Entity`；底線後首字母亦大寫 | `BasicsvcEntity`、`BasicsvcPriceEntity` |

**底線只代表從屬關係**：表名出現底線，代表它是底線前那張表的子表。因此獨立模組一律無底線，例如 `petsize`、`idnum`、`homevisit`、`varietyfee`。

**FK 欄位**：預設為 `{被參照表}uid`。同一張表被參照多次時，改用角色名＋`uid`，例如 `varietyuid`、`coattypeuid`。

**已知同步項目**：後端已改為 `/extrasvc`，前端路由 `extra` 待同步，進度見前端 repo `docs/frontend-todo.md`。
