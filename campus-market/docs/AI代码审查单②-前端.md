# AI 代码审查单 ②（前端全部 · B 主审）

> 按《AI 辅助开发与代码审查》模板填写；对应《三人分工与 Gitee 协作规范》B 第 6 项「主审 AI 代码审查单②」与课堂笔记「目标 2 验收：AI 代码审查质量——审查单②完整；聚焦模板安全（v-html）、列表 `:key`、异步 `await/catch`、响应拆包等；有修改与验证证据」。
> 本单由 B 主审，A / C 交叉评审。

## 1. 基本信息

| 字段 | 内容 |
|---|---|
| 日期 / 阶段 | 2026-12-30，阶段 4–7（联调、交易闭环、AI 发布助手集成） |
| 对应目标 | 目标 2（Vue3 前端 + 单品全栈）+ 目标 3（登录/订单/AI 前端对接） |
| 主审人 | B（前端全部） |
| 组员 | A（后端基座/商品/鉴权，交叉评审）、C（订单/AI/测试，交叉评审） |
| AI 工具 | WorkBuddy（代码生成 + 解释 + 排错建议） |
| 审查方法 | 五步法：先想再问 → 读懂再采用 → 四查风险 → 运行验证 → 记录复盘 |
| 审查范围 | `frontend/src/` 全部：`api/http.js`、`api/session.js`、`api/auth.js`、`api/product.js`、`api/order.js`、`api/ai.js`、`router/index.js`、`App.vue`、`components/ProductFormDialog.vue`、`views/ProductList.vue`、`views/MyProductsView.vue`、`views/MyOrdersView.vue`、`views/LoginView.vue`、`utils/format.js` |
| 依赖的冻结契约 | `01-需求范围单与冻结契约.md`（C 主笔，v1.0）+ A 的 `origin/A` 后端实际返回（以实测为准） |

## 2. AI 生成内容 / 代码位置 / 提示词摘要

| 片段 | 位置 | 当时给 AI 的提示词摘要（目标 + 上下文） |
|---|---|---|
| ① Axios 实例与拦截器 | `src/api/http.js` | 「按笔记封装 axios：`baseURL=/api`；请求拦截自动加 `Authorization: Bearer <token>`；响应拦截按后端统一 `Result{code,message,data}` 判断，`code===200` 直接返回 `data`，其余 reject `Error(message)`，`401` 清登录态跳 `/login?redirect=`；写清为什么」 |
| ② 商品列表 / 详情 / 下单 | `views/ProductList.vue` 的 `fetchProducts`、`showDetail`、`handleOrder`、`handleDelete`、`handleOffShelf` | 「Vue3 `<script setup>` 实现商品市场：keyword/分类/状态筛选、分页、loading/空/错误三态、详情弹窗、下单前可留 remark、本人可编辑/下架/删除；用 Element Plus 表格与分页」 |
| ③ 发布弹窗 + AI 预览确认区 | `components/ProductFormDialog.vue` 的 `generateAi`、`normalizeTags`、`adoptAi`、`handleSubmit` 与 `<slot name="ai-assist">` | 「发布/编辑弹窗：校验标题 2-100、价格两位小数、成色枚举；预留 `<slot name="ai-assist">`；AI 生成描述/标签 → 预览可编辑 → 确认采用填进表单 → 用户再点保存才写库；降级时展示标签与 reason」 |
| ④ 登录/注册 + 注册即登录 | `views/LoginView.vue`、`api/auth.js`、`App.vue` 的 `loginLink` | 「登录/注册双页签；校验与 A 的后端一致；注意 `/api/auth/register` 只返回用户不返回 token，注册成功后自动调用一次 login 拿 token 再 setSession；按 redirect 回跳」 |
| ⑤ 我的商品 / 我的订单 | `views/MyProductsView.vue`、`views/MyOrdersView.vue` 的 `normalizeList`、`roleOf`、`actionsOf`、`orderTitle` 等 | 「订单页按当前用户与订单 buyerId/sellerId 判断买家/卖家视角，按状态渲染按钮（待确认：买家取消、卖家确认/拒绝；已确认：买家完成）；后端返回数组或 PageResult 都要兼容，VO 字段名不确定时做兜底」 |

## 3. 逐行理解（我的解释：输入/状态 → 处理/调用 → 输出/界面）

**片段 ① `http.js`**

- 输入：后端 HTTP 响应体 `{code, message, data}`（后端约定 HTTP 状态始终 200，业务结果看 `code`）。
- 处理：`if (!body || typeof body.code === 'undefined') reject` 防 HTML 错误页被当成功；`code === 200 → return body.data` 只在这一处拆包；否则 `Error(body.message)` 并挂 `err.code`；`401 → clearSession()`，当前不在 `/login` 时 `window.location.assign('/login?redirect=当前path+search')`；网络层错误（断网/超时/后端没起）走第二个回调，有 `error.response.data.message` 优先用它。
- 输出：页面 `const data = await listProducts(...)` 直接得到 `{records,total,page,size,pages}`；`catch (err)` 用 `err.message` 提示。
- 关键判断：**拆包只在拦截器一次**；页面里的 `res.data` 都是错的（见 R7 排查）。

**片段 ② `fetchProducts` / `showDetail`**

- 输入：`filters.keyword/categoryId/status`、`page/pageSize`、用户身份（`currentUser`）。
- 处理：`const seq = ++listSeq` 先记请求序号 → `await listProducts(params)` → 回来先比对 `seq !== listSeq` 则丢弃（防止快切筛选时旧响应覆盖新数据）→ 页码大于 `pages` 时 `return await fetchProducts()` 回退到最大页 → `catch` 只对最新请求写 `loadError` → `finally` 只在仍是本次序号时 `loading=false`。`showDetail` 同理用 `detailSeq`。
- 输出：表格、分页、三态界面；详情弹窗先展示行数据再异步用 `/products/{id}` 刷新（拿到 `categoryName`/`sellerNickname` 与最新状态）。

**片段 ③ `generateAi` / `adoptAi` / `handleSubmit`**

- 输入：表单 `title/categoryId/price/conditionLabel` + 选填 `keywords`（≤100 字）。
- 处理：先 `validateField([...])` 本地校验，不合法不发请求 → `await publishAssist(payload)` 得到 `{description,tags,degraded,reason}` → 不直接信任响应：`String(data.description || '').slice(0,500)`；`normalizeTags(data.tags)`（`String` 化、trim、丢弃空与 >20 字、`Set` 去重、最多 5 个）→ 结果只放进**草稿** `aiDraft`，界面显示「降级模板 / AI 正常」标签、降级时显示可读原因 + `reason` 码 → `adoptAi()` 才把草稿写进 `form.description` → `handleSubmit()` 才调 `createProduct/updateProduct`。
- 输出：AI 区四步提示「1 生成 → 2 预览并编辑 → 3 确认采用 → 4 点保存才落库」；不点确认采用 + 保存，数据库不会变。
- 插槽：整个 AI 面板包在 `<slot name="ai-assist">` 默认内容里，父组件可整体替换（对应分工「B 预留插槽」）。

**片段 ④ 登录/注册**

- 输入：`loginForm` / `registerForm`；`route.query.redirect`。
- 处理：本地校验（用户名 `^[A-Za-z0-9_]{3,50}$`、密码 6–64、确认密码一致、昵称 ≤50）→ 登录 `await login()` 得 `{token,user}`；注册 `await register()` 得 `{id,username,nickname}`（**无 token**）→ 紧接着 `await login({username,password})` 得 token → `setSession(token,user)` 写 localStorage（`campus_market_token` / `campus_market_user`，不存密码）→ `redirectTarget` 只接受 `/` 开头且非 `//`、非 `/login` 的站内路径 → `router.replace`。
- 输出：顶栏显示昵称首字头像与昵称；之后所有请求自动带 token；401 时自动清会话回登录页并带 redirect。

**片段 ⑤ 我的订单分组与按钮**

- 输入：`GET /api/orders/mine?status=&role=` 的返回（数组或 PageResult）、当前登录用户 `id`、当前页签 `role`。
- 处理：`normalizeList(raw)` 统一成数组；`roleOf(order)`：`order.buyerId === 当前用户 id → 'buyer'`，`order.sellerId === 当前用户 id → 'seller'`，都没有则退回页签 `role`；`fetchOrders` 按 `roleOf(o) === role.value` 过滤。`actionsOf(order)` 按 `roleOf` 与 `status` 映射按钮；`runAction` 先 `ElMessageBox.confirm` 二次确认，再分发到 `cancelOrder/rejectOrder/confirmOrder/completeOrder`，成功后 `await fetchOrders()` 刷新。
- 输出：买家页签：待确认显示「取消订单」、已确认显示「确认完成」；卖家页签：待确认显示「确认订单 / 拒绝订单」；终态显示「无需操作」。

## 4. 发现的问题与风险（真实存在，≥2 条）

| 编号 | 风险 | 位置 | 具体表现 | 处理 | 状态 |
|---|---|---|---|---|---|
| R1 | **异步竞态 + loading 提前关闭** | `ProductList.vue` `fetchProducts/showDetail`、`MyProductsView.vue` `fetchMine` | ① 快切筛选/分页时先发后到的旧响应覆盖新结果；② 页码越界 `return fetchProducts()` 未 `await`，外层 `finally` 提前关 loading；③ 连点两条详情旧详情后到覆盖新详情 | 增加 `listSeq`/`detailSeq` 序号丢弃过期响应；改 `return await fetchProducts()/fetchMine()`；`finally` 仅在仍是当前序号时关 loading | **已修改**，构建 + 页面实测通过 |
| R2 | **AI 返回 tags 未净化直接进 `v-for :key="tag"`** | `ProductFormDialog.vue` `generateAi`、标签列表 | 若模型返回重复标签 / >20 字 / 超过 5 个 / 非字符串：`:key="tag"` 重复导致 Vue 节点复用错乱、`@close="removeTag(index)` 删错项；`description` 超 500 字与 `maxlength` 冲突 | 新增 `normalizeTags()`：String 化 + trim + 丢弃空与 >20 字 + `Set` 去重 + 最多 5 个；`description` 先 `slice(0,500)` | **已修改** |
| R3 | **顶部登录链接在登录页拼出 `?redirect=/login`；`goLogin` 写死 `/products`** | `App.vue`、`ProductList.vue` | `/login` 页自身头部 `href="/login?redirect=/login"`，URL 脏；带筛选条件点“登录后发布/下单”回来筛选丢失 | `App.vue` 抽 `loginLink` 计算属性（已在 `/login` 或商品市场时不带 redirect，其余带 `fullPath`）；`goLogin` 改带 `route.fullPath` | **已修改**，DOM 快照确认 `href="/login"` |
| R4 | **模板安全：`v-html` 注入面** | 全 `src/` | 商品 `title/description`、留言 `remark` 来自用户输入或 AI 输出，若用 `v-html` 渲染可被 `<img onerror=...>`/`<script>` 执行（存储型 XSS） | 全项目 `grep -rn "v-html\|innerHTML\|eval(" src` 实际指令 **0 处**（唯一命中是注释「不要用 v-html」）；所有内容用 `{{ }}` 文本插值或 `prop`；为保留换行不使用 `v-html`，改 `.detail-desc { white-space: pre-wrap; word-break: break-word }` | **已拒绝 v-html 方案并加固** |
| R5 | **后端契约差异导致运行期白屏/按钮错乱** | `LoginView.vue` `handleRegister`、`MyOrdersView.vue` `normalizeList/roleOf/actionsOf`、`utils/format.js` | 联调 A 的真实返回发现：① `/auth/register` 只返 `{id,username,nickname}`，原代码 `setSession(data.token, data.user)` 会拿到 `undefined`，注册后处于“假登录”状态；② 契约里 `/orders/mine` 只写 `status?`，未约定 `role`，C 可能返回买家+卖家的全部订单，也可能返回 `PageResult` 而不是数组；③ 订单 VO 的字段名未完全钉死（`productTitle`/`priceSnapshot`/`buyerNickname` 等）；④ 时间返回 ISO `2026-09-28T18:00:00` | ① 注册后自动 `login()` 拿 token，失败切回登录页签；② `normalizeList` 兼容数组/PageResult，`roleOf` 用 `buyerId/sellerId` 与当前用户比对二次分组，请求仍带 `role` 兼容；③ `orderTitle/orderPrice/orderProductStatus/orderBuyer/orderSeller` 做字段兜底；④ 统一 `formatTime()` | **已修改**，真实后端 18 项 + 契约桩 14 项均通过 |
| R6 | **列表 `:key` 规范** | 全部 `.vue` | 逐一核对 9 处模板 `v-for`：`App.vue` 导航 `:key="item.path"`；筛选下拉 `:key="c.id"` / `:key="s"`；成色 `:key="c"`；AI 标签 `:key="tag"`（R2 后保证唯一）；订单操作按钮 `:key="act.key"`；无一处 `:key="index"` | 排查通过；R2 修复后 `:key="tag"` 有唯一性保证 | **已核对** |
| R7 | **响应拆包是否二次拆包** | `src/**` | 全项目 `.data` 仅出现在 `http.js` 三处（axios 原始 `response.data`、`body.data`、`error.response.data`），页面/组件 0 处 `res.data` | 排查通过 | **已核对** |
| R8 | **异步 `await` 是否都有 `catch`** | 全部 `.vue` / `.js` | 走查 39 行 `await`：业务请求都在 `try/catch` 内并 `ElMessage.error(err.message)`；`ElMessageBox.confirm/prompt` 的取消单独 `catch {}` 不报错；`formRef.validate()` 失败 `catch { return }` 不提交；`finally` 复位 `loading/submitting/aiLoading/actingKey`，不会按钮卡死 | 排查通过 | **已核对** |
| R9 | **订单表列宽溢出，固定列遮挡“下单时间”** | `MyOrdersView.vue` 表格 | 真实浏览器截图发现 9 列宽度合计超过 `.page` 的 1180px，`fixed="right"` 的操作列盖住下单时间，只显示 `202... 09:2...` | 压缩列宽（68/180/96/96/112/82/110/150/200 = 1094px），复测截图完整显示 `2026-12-30 09:10:00`，两个按钮同一行 | **已修改**，重截图确认 |

## 5. 采纳 / 修改 / 拒绝及理由

| 建议 | 决定 | 理由 |
|---|---|---|
| AI 建议：详情描述用 `v-html` 保留换行 | **拒绝** | 描述来自用户输入与 AI 生成，`v-html` 直接开 XSS 口子；改文本插值 + `white-space: pre-wrap`，效果一样安全（R4） |
| AI 建议：token 放 Pinia/全局 `window` 方便取用 | **拒绝** | 课堂项目不引 Pinia；`session.js` 的 `ref + localStorage` 已满足响应式顶栏与刷新保持；token 不放 `window` 减少误用面，也不存密码 |
| AI 建议：页面里直接 `axios.get('/api/products')` | **拒绝** | 统一走 `api/*.js` + `http.js`，Bearer 注入与 401 处理只写一处 |
| AI 生成的分页越界 `return fetchProducts()` | **修改** | 改 `return await ...` 并加请求序号（R1） |
| AI 生成的 `aiDraft.tags = [...data.tags]` | **修改** | 改 `normalizeTags` 白名单式清洗（R2） |
| AI 生成：注册成功直接 `setSession(data.token, data.user)` | **修改** | 实测 A 的注册接口不返回 token；注册后补一次 `login()`，并处理“注册成功但自动登录失败”的回退（R5） |
| AI 生成：订单页按页签 `role` 决定按钮 | **修改** | 契约未约定 `role` 参数，改为按 `buyerId/sellerId` 与当前用户比对（`roleOf`），页签仅作 VO 缺字段时的兜底（R5） |
| AI 建议：状态/成色直接写死旧四档 | **修改** | 以冻结契约与 A 的 `@Pattern` 为准，成色补「六成新」（R5） |

## 6. 验证结果与测试证据

| 验证项 | 命令 / 方式 | 实际结果 | 证据位置 |
|---|---|---|---|
| 生产构建 | `cd frontend && npm run build` | `✓ 1687 modules transformed`、`✓ built in 6.21s`，无编译错误（仅 Element Plus 全量引入的 chunk > 500kB 提示） | 本单；`frontend/README.md` |
| 模板安全扫描 | `grep -rn "v-html\|innerHTML\|eval(" frontend/src` | 0 处实际使用（仅 1 行注释说明拒绝 `v-html`） | 本单 R4 |
| `:key` 核对 | `grep -rn "v-for" frontend/src` | 9 处模板 `v-for` 全部带 `:key`，无 index | 本单 R6 |
| 拆包核对 | `grep -rn "\.data\b" frontend/src` | 仅 `api/http.js` 3 处（拦截器内部），页面 0 处二次拆包 | 本单 R7 |
| 异步核对 | `grep -rn "await " frontend/src` 逐条走查 | 39 行 `await` 均在 `try/catch` 或显式取消分支 | 本单 R8 |
| 真实后端联调（经 5173 Vite 代理 → A 的 8080） | Python urllib 脚本，18 项断言 | **18/18 PASS**：列表 total=12、关键词「耳机」=1、图书分类=4、`/products/999999` code=404、无 token `/products/mine` code=401、注册返回 `['id','username','nickname']` 无 token、重复注册 409、错密码 401 统一文案、登录返回 `{token,user}`、空我的商品、发布（六成新）、编辑、详情带 `categoryName/sellerNickname`、下架、重复下架 409、他人编辑 403、删除、删除后详情 404 | `docs/联调记录-目标2.md` |
| 订单 / AI 契约联调 | 契约桩（按冻结契约模拟 C 的接口，其余代理真实后端）14 项断言 | **14/14 PASS**：`/orders/mine` 返回数组合并买卖两侧、前端按 buyerId/sellerId 分组（买 2 卖 1）、状态筛选、下单待确认、重复下单 409、取消、越权动作 409、完成、确认、已确认不能再拒绝、AI 降级 `degraded=true, reason=AI_DISABLED`、AI 正常 `degraded=false`、AI 未登录 401 | `docs/联调记录-目标2.md` 第 3 节 |
| 浏览器渲染 | WorkBuddy 内置浏览器 DOM 快照 + 截图 | `/products` 正常渲染 12 条真实商品、5 个分类、分页；`/login` 渲染登录/注册页签与输入框、提交按钮；`/my-orders?role=buyer` 显示 2 笔（902 待确认→取消订单；903 已确认→确认完成）；`?role=seller` 显示 1 笔（901 待确认→确认订单/拒绝订单）；顶栏显示当前用户昵称；列宽修复后下单时间完整显示 | 本单 R3/R9；`frontend/README.md` |

## 7. 联调 Bug 定位与修复记录（现场可讲）

**Bug 1：注册成功却是“假登录”（R5）**

- 现象：按原设计 `handleRegister` 调 `register()` 后执行 `setSession(data.token, data.user)`；读 A 的 `AuthController` 发现 `POST /api/auth/register` 返回 `Result<AuthUserVO>`，没有 `token`。若照旧写，localStorage 里 token 为空，跳转后受保护接口全部 401。
- 定位：`curl -X POST http://127.0.0.1:8080/api/auth/register` → `{"code":200,"data":{"id":3,"username":"...","nickname":"..."}}`，确认无 token 字段。
- 修复：`handleRegister` 注册成功后用同一账号密码再 `await login()`，`setSession(data.token, data.user)`；自动登录失败则清空密码、切回登录页签并保留用户名，提示手动登录。
- 验证：经 5173 代理「注册（无 token）→ 登录（返回 token+user）」通过；登录页截图与构建通过。

**Bug 2：订单页时间列被固定操作列遮挡（R9）**

- 现象：浏览器截图显示「下单时间」只露出 `202... 09:2...`。
- 定位：`.page` 最大宽度 1180px，订单表 9 列固定宽度合计 1250px，触发横向滚动，`fixed="right"` 的操作列盖住相邻列。
- 修复：把列宽压到总计 1094px（订单号 68、商品 min 180、成交价 96、买家 96、卖家 112、状态 82、留言 min 110、下单时间 150、操作 200）。
- 验证：刷新后截图完整显示 `2026-12-30 09:10:00`，确认/拒绝两个按钮同一行。

**Bug 3：ISO 时间带 `T` 直接展示**

- 现象：A 的 `LocalDateTime` 字段没有 `@JsonFormat`，接口返回 `2026-09-28T18:00:00`，表格与详情里显示带 `T`。
- 修复：新增 `utils/format.js → formatTime()`，统一 `T → 空格` 并截到秒，用在商品详情、我的商品、我的订单。

## 8. 遗留与未覆盖

1. 验证时 C 的订单/AI 后端代码尚未推到 Gitee（`origin/C` 只有冻结契约提交），订单/AI 页用**契约桩**联调；C 合并后需用真实后端复跑一遍订单状态机与 AI 真实/降级路径（前端已做字段兜底，正常无需改动）。
2. 本机浏览器工具的点击事件派发偶发超时，表单提交/弹窗按钮等点击级 E2E 未自动化；已用接口脚本覆盖业务链路，现场前建议双账号人工走一遍完整演示路径。
3. 真实大模型 Key 未配置，前端只按契约验证了 `degraded=true/false` 两种展示；真实模型输出由 C 的后端单测覆盖。
4. Element Plus 全量引入导致 chunk > 500kB 告警，课堂项目可接受，未做按需引入。
