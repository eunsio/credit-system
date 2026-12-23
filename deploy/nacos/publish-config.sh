#!/usr/bin/env sh
# 将本目录下各服务的示例配置发布到 Nacos 配置中心（需 Nacos 已启动且未开启鉴权）
# 用法：sh deploy/nacos/publish-config.sh
#   可用环境变量：NACOS_ADDR（默认 127.0.0.1:8848）、NACOS_USER / NACOS_PASSWORD（开启鉴权时需要）
set -eu

NACOS_ADDR="${NACOS_ADDR:-127.0.0.1:8848}"
GROUP="DEFAULT_GROUP"
cd "$(dirname "$0")"

for file in credit-*.yml; do
  data_id="$file"
  url="http://${NACOS_ADDR}/nacos/v1/cs/configs?dataId=${data_id}&group=${GROUP}&type=yaml"
  if [ -n "${NACOS_USER:-}" ]; then
    url="${url}&username=${NACOS_USER}&password=${NACOS_PASSWORD:-}"
  fi
  code=$(curl -s -o /tmp/nacos-publish.out -w '%{http_code}' -X POST "$url" --data-urlencode "content@${file}" || true)
  result=$(cat /tmp/nacos-publish.out 2>/dev/null || echo "")
  if [ "$code" = "200" ] && [ "$result" = "true" ]; then
    echo "OK   ${data_id}"
  else
    echo "FAIL ${data_id} (http=${code}, body=${result})"
  fi
done
