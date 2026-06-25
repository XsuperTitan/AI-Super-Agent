# 开发与云测 Runbook

## 推荐流程

本地负责开发和调试，云服务器负责 PostgreSQL + pgvector。等 MVP 功能稳定后，再把后端和前端部署到云端。

## 云服务器准备

1. 登录云服务器。
2. 上传 `docker-compose.pgvector.yml` 到 `/opt/ai-super-agent/`。
3. 上传或复制 `scripts/server/*.sh`。
4. 执行 Docker 安装脚本：

```bash
bash scripts/server/bootstrap-docker.sh
```

5. 在 `/opt/ai-super-agent/.env` 配置数据库密码。
6. 启动 PostgreSQL + pgvector：

```bash
bash scripts/server/start-pgvector.sh
```

## 本地连接云数据库

本地后端使用：

```text
DB_URL=jdbc:postgresql://117.72.64.44:5432/ai_super_agent
DB_USERNAME=ai_super_agent
DB_PASSWORD=服务器 .env 中配置的数据库密码
```

## 前端直连云服务器 API

本地前端默认使用 Vite 代理访问 `localhost:8080`。如果后端已经部署在云服务器，可以让前端直接访问云服务器端口：

```powershell
cd frontend
$env:VITE_API_BASE_URL="http://117.72.64.44:8080"
npm run dev
```

如果前端也在云服务器上运行 Vite dev server：

```bash
cd frontend
npm run dev:host
```

后端 CORS 需要包含实际访问前端的来源：

```text
APP_CORS_ALLOWED_ORIGINS=http://localhost:5173,http://117.72.64.44:5173
```

## 安全建议

- 不要把服务器密码、数据库密码、DeepSeek API Key 写入仓库。
- PostgreSQL 学习阶段可以临时开放 5432，但建议尽快限制来源 IP 或改用 SSH tunnel。
- 云服务器 2C2G 建议只先跑 PostgreSQL + pgvector；后端和前端本地开发更轻松。
- 后续完整部署时再加 Nginx、HTTPS 和服务守护。

## MVP 验收路径

1. 打开 `/settings`，确认数据库和 pgvector 就绪。
2. 执行 pgvector smoke test。
3. 打开 `/chat`，创建会话并发送消息。
4. 打开 `/hot/keywords`，创建 `AI Agent` 并手动采集。
5. 打开 `/hot/items` 查看结果。
6. 打开 `/reports` 生成 Markdown 报告。
