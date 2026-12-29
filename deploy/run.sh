#!/usr/bin/env bash
set -euo pipefail
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"
if [[ ! -f server.env ]]; then
  echo "server.env topilmadi. server.env.example dan nusxa olib tokenni kiriting." >&2
  exit 1
fi
set -a
source ./server.env
set +a
if [[ -z "${BOT_TOKEN:-}" || "$BOT_TOKEN" == PASTE_* ]]; then
  echo "server.env ichiga BotFather tokenini kiriting." >&2
  exit 1
fi
mkdir -p data
exec java -Dfile.encoding=UTF-8 -Xms64m -Xmx256m -jar "$SCRIPT_DIR/korrupsiya-bot.jar"
