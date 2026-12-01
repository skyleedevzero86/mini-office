#!/bin/sh
set -u

PROJECT="${COMPOSE_PROJECT:-aibo}"
QUIET="${ALERT_QUIET_SECONDS:-300}"
SENDER="${ALERT_USERNAME:-aibo 도커 알림}"
STATE=/tmp/docker-alerts
mkdir -p "$STATE"

if [ -z "${DISCORD_WEBHOOK_URL:-}" ]; then
  echo "DISCORD_WEBHOOK_URL 이 비어 있어 도커 알림을 보내지 않습니다."
  exec sleep infinity
fi

send() {
  jq -n --arg c "$1" --arg u "$SENDER" '{username: $u, content: $c}' \
    | curl -fsS -H 'Content-Type: application/json' -d @- "$DISCORD_WEBHOOK_URL" >/dev/null \
    || echo "디스코드로 알림을 보내지 못했습니다: $1" >&2
}

echo "도커 알림을 시작합니다. 대상 compose 프로젝트 $PROJECT"

docker events \
  --filter "label=com.docker.compose.project=$PROJECT" \
  --filter type=container \
  --filter event=die \
  --filter event=oom \
  --filter event=health_status \
  --format '{{json .}}' \
| while read -r line; do
    action=$(printf '%s' "$line" | jq -r '.Action')
    name=$(printf '%s' "$line" | jq -r '.Actor.Attributes.name // "알 수 없음"')
    code=$(printf '%s' "$line" | jq -r '.Actor.Attributes.exitCode // ""')
    case "$action" in
      die)
        [ "$code" = "0" ] && continue
        [ "$code" = "143" ] && continue
        text="컨테이너가 멈췄습니다. 이름 $name, 종료 코드 $code"
        ;;
      oom)
        text="컨테이너가 메모리가 모자라 강제로 멈췄습니다. 이름 $name"
        ;;
      "health_status: unhealthy")
        text="컨테이너 상태 검사가 실패했습니다. 이름 $name"
        ;;
      *)
        continue
        ;;
    esac
    key=$(printf '%s-%s' "$name" "$action" | tr -c 'A-Za-z0-9-' '_')
    now=$(date +%s)
    last=$(cat "$STATE/$key" 2>/dev/null || echo 0)
    if [ $((now - last)) -lt "$QUIET" ]; then
      continue
    fi
    echo "$now" > "$STATE/$key"
    send "[aibo 도커] $text"
  done
