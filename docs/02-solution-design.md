# AI 超级智能体 + 热点监控 MVP 方案设计文档

## 1. 方案结论

MVP 推荐采用单体优先架构：

- 后端：Java 21 + Spring Boot 3 + Spring AI。
- 前端：React + Vite + TypeScript。
- 数据库：PostgreSQL，后续启用 pgvector。
- 实时输出：SSE 优先，WebSocket 后续用于通知。
- 热点任务：Spring Scheduling 或 Quartz 起步，后续再拆独立 worker。
- 模型接入：优先使用 OpenAI 兼容接口或 OpenRouter 兼容接口，通过 Spring AI 统一封装。

核心取舍：

- 不在 MVP 阶段同时维护 Java 后端和 Node 后端。
- 热点监控先作为 Spring Boot 内的业务模块实现。
- 参考 `yupi-hot-monitor` 的产品能力和分析流程，不照搬它的 Express 技术栈。
- 等热点采集复杂度上升后，再把爬虫和多源聚合拆成独立 Node/Python worker。

## 2. 为什么这样选型

### 2.1 选择 Spring Boot + Spring AI 做主后端

`yu-ai-agent` 的主线是 AI Agent、RAG、Tool Calling、MCP、SSE 和服务化，Spring AI 与这个目标更贴合。根据当前 Spring AI 文档，ChatClient 支持流式输出，RAG 可通过 VectorStore 和 Advisor 组合，工具调用可通过 ToolCallback 集成，MCP 工具也能转换为 Spring AI 工具回调。

因此，智能体主链路放在 Spring Boot 中更利于学习和长期演进。

### 2.2 为什么不在 MVP 采用双后端

`yupi-hot-monitor` 使用 Express 5 + React + OpenRouter + Socket.io，适合快速构建热点工具。但你的项目目标不是单独做热点工具，而是做“带热点监控能力的 AI 超级智能体”。如果一开始拆成 Java Agent 服务 + Node 热点服务，会增加接口联调、鉴权、部署、日志和数据一致性成本。

MVP 更适合先把热点监控作为 Spring Boot 的一个模块，保留清晰接口，后续再拆。

### 2.3 前端选择 React

热点监控和智能体工作台都适合组件化 UI：聊天窗口、任务状态、关键词表单、热点列表、筛选器、报告预览。React 当前推荐通过组件组合、`useState` 管理局部状态，复杂页面状态可提取为 `useReducer`，实时连接等副作用放入 Effect 中管理。MVP 不需要引入过重的前端框架。

## 3. 总体架构

```mermaid
flowchart LR
  User["用户"] --> Web["React 工作台"]
  Web -->|SSE| ChatApi["Chat API"]
  Web -->|REST| HotApi["热点监控 API"]
  Web -->|REST| ReportApi["报告 API"]

  ChatApi --> Agent["SuperAgent 编排层"]
  Agent --> LLM["大模型服务"]
  Agent --> Tools["工具层"]
  Agent --> Memory["会话记忆"]
  Agent --> HotQuery["热点查询工具"]

  HotApi --> HotService["热点监控服务"]
  HotService --> Scheduler["任务调度"]
  Scheduler --> SearchSources["搜索源适配器"]
  SearchSources --> Analyze["AI 分析服务"]
  Analyze --> LLM

  Tools --> SearchTool["联网搜索"]
  Tools --> ScrapeTool["网页抓取"]
  Tools --> ReportTool["报告生成"]

  Memory --> DB["PostgreSQL"]
  HotService --> DB
  Agent --> Vector["pgvector / VectorStore"]
```

## 4. 后端模块设计

### 4.1 agent 模块

职责：

- 接收用户任务。
- 维护会话上下文。
- 选择并调用工具。
- 整合工具结果。
- 通过 SSE 返回流式回答。

核心类建议：

- `SuperAgentService`
- `ChatSessionService`
- `AgentToolRegistry`
- `StreamingChatController`

MVP 实现策略：

- 第一版不实现完整复杂规划器。
- 先实现“模型 + 工具白名单 + 工具结果注入”的轻量 Agent。
- ReAct 循环作为 Phase 3 以后增强。

### 4.2 tool 模块

工具统一抽象：

```text
ToolDefinition
- name
- description
- inputSchema
- execute(input)
```

MVP 工具：

- `WebSearchTool`
- `WebScrapeTool`
- `HotSearchTool`
- `MarkdownReportTool`

安全边界：

- 不开放终端命令工具。
- 不允许任意文件写入。
- 外部请求设置超时、重试和域名黑名单。

### 4.3 hot-monitor 模块

职责：

- 管理关键词。
- 执行采集任务。
- 聚合多来源结果。
- 调用 AI 分析。
- 保存分析结果。

核心类建议：

- `HotKeywordService`
- `HotCollectService`
- `HotAnalyzeService`
- `HotSourceAdapter`
- `HotMonitorScheduler`

数据源适配器：

- `BingSearchAdapter`
- `HackerNewsAdapter`
- `BilibiliSearchAdapter`

MVP 先支持手动触发，定时任务随后开启。

### 4.4 rag 模块

Phase 1 可先不做完整 RAG，只预留接口。

Phase 2 或 Phase 4 再加入：

- 文档上传。
- 文档切分。
- 向量化。
- pgvector 存储。
- 基于 VectorStore 的检索增强。

### 4.5 report 模块

职责：

- 根据热点结果生成 Markdown 报告。
- 支持按关键词、时间范围、来源筛选。
- 后续支持导出 PDF。

MVP 报告结构：

- 今日摘要。
- 高优先级热点。
- 技术趋势。
- 可行动建议。
- 原始链接列表。

## 5. 数据模型设计

### 5.1 chat_session

| 字段 | 说明 |
| --- | --- |
| id | 会话 ID |
| title | 会话标题 |
| created_at | 创建时间 |
| updated_at | 更新时间 |

### 5.2 chat_message

| 字段 | 说明 |
| --- | --- |
| id | 消息 ID |
| session_id | 会话 ID |
| role | user / assistant / tool |
| content | 消息内容 |
| metadata | 工具调用等扩展信息 |
| created_at | 创建时间 |

### 5.3 hot_keyword

| 字段 | 说明 |
| --- | --- |
| id | 关键词 ID |
| name | 关键词 |
| description | 监控说明 |
| enabled | 是否启用 |
| interval_minutes | 监控间隔 |
| sources | 数据源配置 |
| created_at | 创建时间 |
| updated_at | 更新时间 |

### 5.4 hot_item

| 字段 | 说明 |
| --- | --- |
| id | 热点 ID |
| keyword_id | 关键词 ID |
| source | 来源 |
| title | 标题 |
| url | 链接 |
| raw_content | 原始内容 |
| published_at | 发布时间 |
| collected_at | 采集时间 |
| relevance_score | 相关性 |
| importance_score | 重要性 |
| credibility_score | 可信度 |
| summary | AI 摘要 |
| reason | 分析理由 |

### 5.5 agent_run

| 字段 | 说明 |
| --- | --- |
| id | 运行 ID |
| session_id | 会话 ID |
| user_goal | 用户目标 |
| status | running / success / failed |
| steps | 执行步骤 JSON |
| started_at | 开始时间 |
| finished_at | 结束时间 |

## 6. API 设计

### 6.1 智能体接口

- `POST /api/chat/sessions`：创建会话。
- `GET /api/chat/sessions`：查询会话列表。
- `GET /api/chat/sessions/{id}/messages`：查询消息。
- `GET /api/chat/stream?sessionId=xxx&message=xxx`：SSE 流式对话。

### 6.2 热点接口

- `POST /api/hot/keywords`：创建关键词。
- `GET /api/hot/keywords`：查询关键词。
- `PATCH /api/hot/keywords/{id}`：更新关键词。
- `POST /api/hot/keywords/{id}/run`：手动触发采集。
- `GET /api/hot/items`：查询热点结果。
- `GET /api/hot/items/{id}`：查询热点详情。

### 6.3 报告接口

- `POST /api/reports/hot`：生成热点报告。
- `GET /api/reports/{id}`：查询报告。

## 7. 前端页面设计

### 7.1 布局

工作台采用三栏或两栏布局：

- 左侧：会话、关键词、导航。
- 中间：主工作区。
- 右侧：工具调用、热点详情或报告预览。

### 7.2 页面

- `/chat`：智能体对话。
- `/hot/keywords`：关键词管理。
- `/hot/items`：热点列表。
- `/reports`：报告生成和查看。
- `/settings`：模型、搜索源、通知配置。

### 7.3 组件

- `ChatPanel`
- `MessageList`
- `ToolCallTimeline`
- `KeywordTable`
- `HotItemList`
- `HotItemFilters`
- `ReportPreview`
- `ModelSettingsForm`

## 8. AI 提示词设计

### 8.1 热点分析 Prompt

输入：

- 用户关键词。
- 查询扩展词。
- 搜索结果标题。
- 搜索结果正文片段。
- 来源信息。

输出 JSON：

```json
{
  "relevanceScore": 85,
  "importanceScore": 70,
  "credibilityScore": 75,
  "summary": "这条内容说明某 AI Agent 框架发布了新版本，值得关注其工具调用能力变化。",
  "reason": "标题和正文直接提到关键词，来源可信度中等，内容包含版本发布信息。"
}
```

### 8.2 报告生成 Prompt

目标：

- 汇总一组热点。
- 按重要性排序。
- 给出开发者视角的关注建议。
- 保留原始链接。

## 9. 配置设计

环境变量：

```text
SERVER_PORT=8080
DATABASE_URL=jdbc:postgresql://localhost:5432/ai_super_agent
MODEL_PROVIDER=openai-compatible
OPENAI_API_KEY=
OPENAI_BASE_URL=
SEARCH_API_KEY=
HOT_MONITOR_DEFAULT_INTERVAL_MINUTES=360
```

## 10. 演进路线

### 10.1 MVP

- Spring Boot 后端。
- React 工作台。
- SSE 对话。
- 会话持久化。
- 关键词管理。
- 手动热点采集。
- AI 热点分析。
- 智能体查询热点并生成总结。

### 10.2 V1

- 定时监控。
- WebSocket 通知。
- 邮件通知。
- RAG 知识库。
- pgvector 检索。
- 更多搜索源。

### 10.3 V2

- ReAct 多步规划。
- MCP 服务接入。
- PDF 报告。
- Agent Skill 包。
- 热点采集独立 worker。

### 10.4 V3

- 多智能体协作。
- 任务队列。
- 权限系统。
- 多用户。
- 部署观测和成本统计。

## 11. 风险和应对

| 风险 | 表现 | 应对 |
| --- | --- | --- |
| 数据源不稳定 | 搜索失败、限流、结果质量低 | 多源适配、失败降级、缓存 |
| AI 分析成本高 | 每条热点都调用模型 | 先关键词预过滤，再批量分析 |
| 智能体失控 | 调用高风险工具 | 工具白名单、权限分级、超时 |
| 技术栈过重 | 学习路线发散 | MVP 单体优先，模块边界清晰 |
| 结果不可信 | 热点误判 | 显示评分理由和原始链接，不隐藏不确定性 |

## 12. 第一周开发建议

1. 初始化 Spring Boot + React 项目。
2. 打通数据库连接和基础表。
3. 完成 Chat SSE 接口。
4. 完成前端 ChatPanel。
5. 完成关键词 CRUD。
6. 完成一个搜索源适配器。
7. 完成热点 AI 分析。
8. 让智能体可以读取热点并生成总结。

## 13. 当前方案引用

- `liyupi/yu-ai-agent`：https://github.com/liyupi/yu-ai-agent
- `liyupi/yupi-hot-monitor`：https://github.com/liyupi/yupi-hot-monitor
- Spring AI 文档：Context7 `/spring-projects/spring-ai/v1.1.2`
- React 文档：Context7 `/reactjs/react.dev`
- Express 5 文档：Context7 `/expressjs/express/v5.2.0`
