# 校园二手交易平台 · 前端（B｜前端全部）

Vue 3 + Vite 5 + Element Plus + Vue Router + Axios。所有接口走 Vite 代理 `/api` → 后端 `http://127.0.0.1:8080`，与 A 的鉴权/商品接口、C 的订单/AI 接口按《01-需求范围单与冻结契约》对齐。

## 一、B 的 6 项职责与对应文件

| 职责 | 落地位置 |
|---|---|
| 1. 前端骨架：`package.json` / Vite 代理、`App.vue`、路由、`api/http.js`、mock 列表；`ProductFormDialog.vue` 预留 `<slot name="ai-assist">` | `package.json`、`vite.config.js`、`src/App.vue`、`src/router/index.js`、`src/api/http.js`、`src/mock/products.js`、`src/components/ProductFormDialog.vue` |
| 2. 商品列表 / 搜索 / 筛选 / 分页 / 新增 / 编辑 / 详情 / 删除 + 真实接口联调 | `src/views/ProductList.vue`、`src/views/MyProductsView.vue`、`src/api/product.js` |
| 3. 登录 / 注册页、token 存储与 Axios 注入 | `src/views/LoginView.vue`、`src/api/auth.js`、`src/api/session.js`、`src/api/http.js` |
| 4. 商品详情下单、我的商品、我的订单、按状态显示按钮 | `src/views/ProductList.vue`（详情弹窗下单）、`src/views/MyOrdersView.vue`、`src/api/order.js` |
| 5. AI 生成 → 预览 → 编辑 → 确认采用 → 保存区 + 降级标签 | `src/components/ProductFormDialog.vue`（AI 面板在 `<slot name="ai-assist">` 默认内容里）、`src/api/ai.js` |
| 6. 主审 AI 代码审查单② | `../docs/AI代码审查单②-前端.md` |

辅助：`src/utils/format.js`（把后端 `LocalDateTime` 的 ISO 时间 `2026-09-28T18:00:00` 展示成 `2026-09-28 18:00:00`）；`src/assets/main.css`（主题与通用样式）。

## 二、启动

前置：后端已在 `http://127.0.0.1:8080` 运行（A 的 `backend`，数据库 `campus_market` 已执行 `sql/init.sql → migrate_v2.sql → seed_v2.sql`）。

```bash
cd frontend
npm install
npm run dev          # http://127.0.0.1:5173
```

生产构建：`npm run build`（产物在 `frontend/dist/`）。

可选环境变量（复制 `.env.example` 为 `.env.local`，该文件已被根 `.gitignore` 忽略）：

| 变量 | 默认 | 作用 |
|---|---|---|
| `VITE_USE_MOCK` | `false` | `true` 时商品列表/详情/分类走 `src/mock/products.js`（与 `seed_v2.sql` 12 商品对齐，无后端也能看页面）；写操作会提示连接真实后端 |
| `VITE_PROXY_TARGET` | `http://127.0.0.1:8080` | Vite 代理转发目标，后端不在本机 8080 时覆盖 |

## 三、与冻结契约的接口映射

统一响应 `Result{code,message,data}`，HTTP 始终 200，业务码看 `code`：`http.js` 响应拦截器在 `code===200` 时直接拆出 `data`，其余 `reject(Error(message))`；`code===401` 清空登录态并跳 `/login?redirect=当前页`。请求拦截器自动加 `Authorization: Bearer <token>`。

| 接口 | 前端调用 | 页面 |
|---|---|---|
| `POST /api/auth/register` | `api/auth.js → register()` | `LoginView.vue`（注册页签） |
| `POST /api/auth/login` | `api/auth.js → login()` | `LoginView.vue`（登录页签 / 注册后自动登录） |
| `GET /api/categories` | `api/product.js → listCategories()` | 列表筛选、发布弹窗 |
| `GET /api/products` | `api/product.js → listProducts()` | `ProductList.vue` |
| `GET /api/products/mine` | `api/product.js → listMyProducts()` | `MyProductsView.vue` |
| `GET /api/products/{id}` | `api/product.js → getProduct()` | 详情弹窗 |
| `POST/PUT/DELETE /api/products...`、`POST /api/products/{id}/off-shelf` | `createProduct/updateProduct/deleteProduct/offShelfProduct` | 发布/编辑弹窗、列表/我的商品 |
| `POST /api/orders`、`GET /api/orders/mine`、`POST /api/orders/{id}/cancel\|reject\|confirm\|complete` | `api/order.js` | 下单、`MyOrdersView.vue` |
| `POST /api/ai/publish-assist` | `api/ai.js → publishAssist()` | `ProductFormDialog.vue` |

### 对接 A 后端时做的契约适配（真实联调发现）

1. **注册不返回 token**：`POST /api/auth/register` 只返回 `{id, username, nickname}`。`LoginView.handleRegister` 注册成功后立刻用同一账号调一次 `login()` 拿 JWT，再 `setSession()` 实现「注册并登录」；若自动登录失败则切回登录页签并保留用户名。
2. **没有 `/api/auth/me`**：不调用它，登录态用户信息来自登录响应 `{token, user}`。
3. **成色枚举含「六成新」**：`ProductFormDialog.CONDITIONS = ['全新','九成新','八成新','七成新','六成新']`，与 A 的 `@Pattern` 一致。
4. **时间格式**：A 的 `LocalDateTime` 默认输出 `2026-09-28T18:00:00`，统一经 `utils/format.js → formatTime()` 展示。
5. **下架/删除/越权错误**：后端返回 `code=403/404/409`，拦截器转成 Error，页面 `ElMessage.error(err.message)` 原样提示（如「无权操作他人商品」「仅「在售」商品可下架」「商品存在有效订单，不能删除」）。

### 对接 C 的订单/AI 契约时的防错设计

- **`GET /api/orders/mine`**：契约只约定 `status?`，未约定 `role`，且返回体可能是数组或 `PageResult`。`MyOrdersView` 同时做了：
  - `normalizeList()` 兼容 `[...]` 与 `{records:[...]}`；
  - 请求同时带 `role`（兼容按角色过滤的实现）；
  - `roleOf(order)` 用订单的 `buyerId`/`sellerId` 对比当前登录用户 `id` 做二次分组（VO 没带这两个字段时退回页签 role）；
  - 展示字段兜底：`orderTitle/orderPrice/orderProductStatus/orderBuyer/orderSeller` 兼容 `productTitle|title`、`priceSnapshot|price`、`*Nickname|*Name`。
- **订单按钮**（`actionsOf`，只做交互提示，权限和状态校验仍由后端兜底）：
  - 买家：`待确认 → 取消订单`，`已确认 → 确认完成`；
  - 卖家：`待确认 → 确认订单 / 拒绝订单`；
  - 终态（已完成/已取消/已拒绝）无按钮。
- **AI 发布助手**：只发 `{title,categoryId,price,conditionLabel,keywords}`，只展示 `{description,tags,degraded,reason}`；`degraded=true` 时同时显示「降级模板」标签、可读原因和 `reason` 原始码（如 `AI_DISABLED`）；`description` 截 500 字、`tags` 去重/≤20 字/最多 5 个后进入草稿，必须点「确认采用」→「保存商品」才写库。

## 四、页面速览

- `/products` 商品市场：Hero 统计（符合条件商品数 / 每页条数）、关键词搜索、分类/状态筛选、分页（5/10/20/50）、发布闲置、详情弹窗（含下单留言、本人可编辑/下架/删除）、错误重试三态。
- `/login` 登录/注册：双页签，校验与后端一致（用户名 `^[A-Za-z0-9_]{3,50}$`、密码 6–64 位、确认密码一致、昵称 ≤50），登录后按 `redirect` 回跳（仅站内路径）。
- `/my-products` 我的商品：仅当前用户（`/api/products/mine`），状态筛选、编辑/下架（仅在售）/删除（在售、已下架），锁定/售出显示说明。
- `/my-orders` 我的订单：我买到的 / 我卖出的 两个视角 + 状态筛选 + 状态对应按钮 + 操作二次确认。

## 五、验证记录（2026-12-30）

| 项目 | 结果 |
|---|---|
| `npm run build` | 通过，1687 modules，6.21s（仅 Element Plus 全量引入的 chunk 体积提示） |
| 经 Vite 代理对 A 后端真实联调（认证 + 商品全流程 18 项） | 18/18 PASS，详见 `../docs/联调记录-目标2.md` |
| 契约桩（C 的订单/AI 按冻结契约伪造，其余走真实后端）14 项 | 14/14 PASS |
| 浏览器渲染 | 商品市场（12 条真实数据、5 分类、分页）、登录页、我的订单（买家视角 2 单含取消/确认完成；卖家视角 1 单含确认/拒绝）均正常渲染 |
| 安全/规范扫描 | 0 处 `v-html`（仅注释提到）；9 处模板 `v-for` 均带 `:key` 且非 index；39 行 `await` 均在 `try/catch` 或显式取消分支 |

## 六、待 C 合并后需真机复核的点

1. C 的 `/api/orders/**` 与 `/api/ai/publish-assist` 合入后，用真实后端替换契约桩再跑一遍订单状态机与 AI 正常/降级演示（前端无需改代码，除非 C 的 VO 字段与兜底命名都不同）。
2. 浏览器工具点击事件在本机超时，表单提交/弹窗按钮等点击级 E2E 未自动化，现场前建议双账号人工走一遍：发布 → 下单 → 取消/拒绝 → 确认 → 完成，AI 正常/降级。
