# Cloud deployment

This folder is copied to `/opt/ai-super-agent` on the cloud server.

Expected files after packaging:

```text
/opt/ai-super-agent/
  docker-compose.yml
  .env
  backend/ai-super-agent.jar
  frontend/dist/
  frontend/nginx.conf
```

Start:

```bash
docker compose up -d
docker compose ps
```

Frontend URL:

```text
http://117.72.64.44:5173
```

