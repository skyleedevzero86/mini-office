#!/bin/sh
set -u

INTERVAL="${STATUS_INTERVAL_SECONDS:-60}"
TITLE="${STATUS_TITLE:-aibo 서버 상태}"
SENDER="${STATUS_USERNAME:-aibo 상태판}"
TARGETS="${STATUS_TARGETS:-gateway=http://gateway:8080/actuator/health auth=http://auth:8081/actuator/health operation=http://operation:8082/actuator/health governance=http://governance:8083/actuator/health agent=http://agent:8084/actuator/health mcp=http://mcp:8085/actuator/health content-meta=http://content-meta:8086/api/catalog/tmdb/status}"
PROJECT="${COMPOSE_PROJECT:-aibo}"
STATE=/tmp/status-board
mkdir -p "$STATE"

if [ -z "${DISCORD_WEBHOOK_URL:-}" ]; then
  echo "DISCORD_WEBHOOK_URL 이 비어 있어 상태판을 보내지 않습니다."
  exec sleep infinity
fi

BASE="${DISCORD_WEBHOOK_URL%%\?*}"

post_alert() {
  jq -n --arg c "$1" --arg u "$SENDER" '{username: $u, content: $c}' \
    | curl -fsS -H 'Content-Type: application/json' -d @- "$BASE" >/dev/null \
    || echo "디스코드로 알림을 보내지 못했습니다: $1" >&2
}

usage_of() {
  [ -S /var/run/docker.sock ] || return 0
  command -v docker >/dev/null 2>&1 || return 0
  timeout 15 docker stats --no-stream --format '{{.Name}} {{.MemUsage}} {{.CPUPerc}}' 2>/dev/null \
    | awk -v p="$PROJECT" -v s="$1" '$1 ~ ("^" p "[-_]" s "[-_]") {print $2 " " $3 " " $4 " CPU " $5; exit}'
}

check() {
  code=$(curl -s -o /tmp/status-body -w '%{http_code}' -m 5 "$1" || echo 000)
  if [ "$code" = "200" ]; then
    if grep -q '"status"' /tmp/status-body && ! grep -q '"status":"UP"' /tmp/status-body; then
      echo DOWN
    else
      echo UP
    fi
  else
    echo DOWN
  fi
}

echo "상태판을 시작합니다. 확인 주기 ${INTERVAL}초"

while true; do
  lines=""
  up=0
  total=0
  for target in $TARGETS; do
    name="${target%%=*}"
    url="${target#*=}"
    total=$((total + 1))
    status=$(check "$url")
    previous=$(cat "$STATE/$name" 2>/dev/null || echo UNKNOWN)
    echo "$status" > "$STATE/$name"
    if [ "$status" = "UP" ]; then
      up=$((up + 1))
      mark="🟢"
    else
      mark="🔴"
    fi
    usage=$(usage_of "$name")
    lines="${lines}${mark} **${name}** ${status}${usage:+ · $usage}
"
    if [ "$previous" = "UP" ] && [ "$status" = "DOWN" ]; then
      post_alert "🔴 [$TITLE] $name 서버가 응답하지 않습니다."
    elif [ "$previous" = "DOWN" ] && [ "$status" = "UP" ]; then
      post_alert "🟢 [$TITLE] $name 서버가 다시 정상입니다."
    fi
  done

  if [ "$up" -eq "$total" ]; then color=5763719; else color=15548997; fi
  now=$(TZ=UTC-9 date '+%Y-%m-%d %H:%M:%S')
  payload=$(jq -n --arg u "$SENDER" --arg t "$TITLE" --arg d "$lines" --arg f "정상 $up / 전체 $total · 마지막 확인 $now · ${INTERVAL}초마다 고침" --argjson c "$color" \
    '{username: $u, embeds: [{title: $t, description: $d, color: $c, footer: {text: $f}}]}')

  message_id=$(cat "$STATE/message-id" 2>/dev/null || true)
  if [ -n "$message_id" ]; then
    code=$(printf '%s' "$payload" | curl -s -o /dev/null -w '%{http_code}' -X PATCH -H 'Content-Type: application/json' -d @- "$BASE/messages/$message_id")
    [ "$code" = "200" ] || message_id=""
  fi
  if [ -z "$message_id" ]; then
    printf '%s' "$payload" | curl -s -H 'Content-Type: application/json' -d @- "$BASE?wait=true" \
      | jq -r '.id // empty' > "$STATE/message-id"
  fi

  sleep "$INTERVAL"
done
