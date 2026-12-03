### 账单agent
- Python 脚本
  - 监听消费信息: 监听微信支付通知 -- POST 到主应用 /ingest 接口
  - 监听输入框信息脚本: 监听聊天框输入 → POST 到主应用的 /chat 接口 → 拿到自然语言回复后，用 wcferry 的 send_text 发回聊天框。

- SpringBoot / AI 
  - /ingest 接口（消费入库）：接收 Python 推送的原始消费消息 → ChatClient.entity() 解析为账单对象 → Mapper 插入数据库。这条链路与查询功能解耦，不涉及工具调用。
  - /chat 接口（统一对话入口）：接收输入框任意内容 → 交给主控 ChatClient 处理。Controller 本身不包含任何“这是查账单还是查日程”的判断逻辑，它只负责转发。
  - 主控 ChatClient（能力路由器）：构建时注册所有可用工具（账单查询 MCP 工具、未来的日程工具、提醒工具等）。模型根据用户输入自动决定调用哪个工具，或直接回复。这是“多功能扩展”的核心——新增功能只需注册新工具，/chat 接口代码零改动。
  - 工具注册中心（配置层）：通过 ToolCallbackProvider 聚合 MCP 客户端发现的工具，以及本地 @Tool 注解的方法。新增一个功能 = 新增一个 MCP 服务器或一个 @Tool 类，然后在 ChatClient 构建时多挂一个来源。

- MCP 服务器集群（按功能拆分）
  - 账单查询 MCP 服务器：接收自然语言 → 生成只读 SQL → 查询账单库 → 返回结果。只暴露查询工具，不处理写入。
  - 未来其他功能 MCP 服务器（如日程、提醒）：各自独立部署，暴露自己的工具。主应用通过 MCP 客户端配置逐个接入，互不干扰。每个服务器内部可以有自己的逻辑，主应用不需要知道细节。

- log 日志 Slf4j, Knife4j 接口文档
  - 主控转发时发送的内容

- Tool
  - 本地 `@Tool` 工具
    - 天气查询：根据用户输入返回天气信息，支持写死数据或调用真实天气接口。
  - 数据库工具
    - 接收支付信息后处理并插入数据库
    - 接收消息插入分类信息
    - 根据输入的自然语言查询数据库内容，入参为模型生成的只读 SELECT 语句
  - MCP 工具
    - 账单查询：接收自然语言查询请求 → 生成只读 SQL → 查询账单库 → 返回结果；只暴露查询能力，不处理写入。
  - 工具注册与路由
    - 通过 `ToolCallbackProvider` 聚合本地 `@Tool` 方法和 MCP 客户端发现的工具。
    - 主控 ChatClient 构建时统一注册所有工具，模型根据用户输入自动决定调用哪个工具或直接回复。
    - 新增工具只需新增本地 `@Tool` 类或接入新的 MCP 服务器，`/chat` 接口代码无需改动。

#### 简单的内容
- 天气,写死/查
- 

##### 数据库：
账单表：id, 交易时间, 交易类型, 交易对方, 商品, 收/支, 金额, 支付方式, 当前状态, 交易单号, 商户单号, 备注
分类表: id, 分类name, 新增时间
分类关系表: id, 账单id, 分类id, 新增时间, 备注
---------------
每次插入都缓存商品: 包含商品, 用于找到商品有哪些, 缓存时间, 分类值
若分类/备注中没有找到, 找缓存的商品
----------------
用交易对方/收单机构, 商品进行自动分类
---------------
@tool
接收微信消息, 可以增加分类插入

------
输入撤回刚刚修改的操作


### 配置

##### 后端（src/main/resources）
- `application.yaml`（公共配置）
  - 端口 `9090`，`context-path: /api`，所有接口统一带 `/api` 前缀
  - `spring.profiles.active: dev`，环境差异（数据源、密钥）集中在 `application-dev.yaml`
  - SQL 初始化：启动时执行 `classpath:sql/schema.sql` + `classpath:sql/data.sql`（sql 子目录不在默认扫描位置，需显式指定）
  - AI：OpenAI 兼容协议接入 DeepSeek，`chat.model: deepseek-v4-flash`，超时 30s
  - 工具调用上限：单工具默认 3 次、`selectContent` 1 次、总调用 6 次，超限返回错误响应
  - 接口文档：启动后访问 `http://localhost:9090/api/doc.html`（Knife4j）
- `application-dev.yaml`（开发环境）
  - 数据源：默认 H2 内存库（`jdbc:h2:mem:springai;MODE=MySQL`），重启数据清空
  - AI 密钥：`spring.ai.openai.api-key`（填入自己的 key）、`base-url: https://api.deepseek.com`
- 编译环境：JDK 27、Spring Boot 4.1.2、Spring AI 2.0.1

```yaml
# application-dev.yaml 关键项
spring:
  datasource:
    url: jdbc:h2:mem:springai;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1
    driver-class-name: org.h2.Driver
    username: sa
    password: ""
  ai:
    openai:
      api-key: <你的 DeepSeek API Key>
      base-url: https://api.deepseek.com
```

##### 数据库
- 默认：H2 内存库（MySQL 兼容模式），表结构见 `src/main/resources/sql/schema.sql`，启动自动建表并灌入 `data.sql`
- 切换 Oracle：按 `schema.sql`（Oracle 12c+ 语法）手工建表，替换 `application-dev.yaml` 中的 url / driver / 账号密码即可
- 四张表：`bill`（账单流水）、`category`（分类字典）、`merchant_category_mapping`（商户→分类规则缓存）、`bill_category`（账单↔分类关系）

##### 前端（frontend）
- 开发端口 `5173`，通过 Vite 代理转发：`/api` → `http://localhost:9090`，规避跨域
- 后端必须运行在 `9090` 端口，否则需同步修改 `frontend/vite.config.js` 中的代理 target

```js
// vite.config.js
server: {
  port: 5173,
  proxy: {
    '/api': { target: 'http://localhost:9090', changeOrigin: true }
  }
}
```


### 运行
##### 后端
根据sql创建 Oracle 数据库，连接数据库，运行

##### 前端
cd e:\learn\springai\frontend
npm.cmd install   # 已执行过
npm.cmd run dev   # 访问 http://localhost:5173

### todo
用熔断使得模型不会一直循环
用不同的模型，更轻量/专用/自己微调的，进行理解