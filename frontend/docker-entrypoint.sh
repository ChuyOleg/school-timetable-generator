#!/bin/sh
set -eu

: "${API_BASE_URL:?API_BASE_URL must be set}"

jq -n --arg apiBaseUrl "$API_BASE_URL" '{apiBaseUrl: $apiBaseUrl}' \
  > /usr/share/nginx/html/assets/runtime-config.json.tmp
mv /usr/share/nginx/html/assets/runtime-config.json.tmp \
  /usr/share/nginx/html/assets/runtime-config.json

exec "$@"
