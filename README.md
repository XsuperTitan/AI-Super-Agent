# AI 超级智能体 + 热点监控

个人 AI Agent MVP：Spring Boot + Spring AI + PostgreSQL/pgvector + React 工作台。当前版本已包含对话、热点关键词、手动采集、热点报告、系统状态和 pgvector smoke test 的首版纵切片。

## 项目结构

- `backend/`：Spring Boot 3 后端，DeepSeek 接入，Flyway 初始化 PostgreSQL + pgvector。
- `frontend/`：React + Vite + TypeScript 工作台。
- `docker-compose.pgvector.yml`：云服务器 PostgreSQL + pgvector Compose。
- `scripts/server/`：云端 Docker 和 pgvector 启动脚本。
- `docs/`：需求文档和方案设计。

## 本地开发

后端：

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

前端：

```powershell
cd frontend
npm install
npm run dev
```

访问：

```text
http://localhost:5173
```

如果你要让前端直连云服务器后端端口，启动前设置：

```powershell
$env:VITE_API_BASE_URL="http://117.72.64.44:8080"
npm run dev
```

如果前端 dev server 也跑在云服务器上，并希望直接访问 `http://117.72.64.44:5173`：

```bash
npm run dev:host
```

同时后端需要允许对应前端来源：

```text
APP_CORS_ALLOWED_ORIGINS=http://localhost:5173,http://117.72.64.44:5173
```

## 环境变量

复制 `.env.example` 并在本机或运行环境中设置真实值。不要提交 `.env`。

```text
DEEPSEEK_API_KEY=
DEEPSEEK_BASE_URL=https://api.deepseek.com
DEEPSEEK_MODEL=deepseek-chat

DB_URL=jdbc:postgresql://117.72.64.44:5432/ai_super_agent
DB_USERNAME=ai_super_agent
DB_PASSWORD=
APP_STORAGE_ROOT=./runtime-data
```

## 云端 PostgreSQL + pgvector

把 `docker-compose.pgvector.yml` 复制到云服务器 `/opt/ai-super-agent/`，并在同目录创建 `.env`：

```text
POSTGRES_DB=ai_super_agent
POSTGRES_USER=ai_super_agent
POSTGRES_PASSWORD=请设置强密码
POSTGRES_PORT=5432
```

然后执行：

```bash
bash scripts/server/bootstrap-docker.sh
bash scripts/server/start-pgvector.sh
```

首次后端启动会通过 Flyway 执行：

```sql
CREATE EXTENSION IF NOT EXISTS vector;
```

## 验证

```powershell
cd backend
.\mvnw.cmd -DskipTests package

cd ..\frontend
npm run build
```

已验证通过：

- 后端编译打包。
- 前端 TypeScript + Vite 构建。

## 文档

- [需求文档](./docs/01-requirements.md)
- [方案设计文档](./docs/02-solution-design.md)
