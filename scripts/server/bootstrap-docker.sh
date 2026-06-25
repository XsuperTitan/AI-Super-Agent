#!/usr/bin/env bash
set -euo pipefail

if command -v docker >/dev/null 2>&1; then
  echo "Docker already installed: $(docker --version)"
else
  curl -fsSL https://get.docker.com | sh
  systemctl enable --now docker
fi

if docker compose version >/dev/null 2>&1; then
  echo "Docker Compose available: $(docker compose version)"
else
  echo "Docker Compose plugin was not detected. Install docker-compose-plugin with your distro package manager."
  exit 1
fi

echo "Docker is ready."

