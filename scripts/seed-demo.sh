#!/usr/bin/env bash
# Reads only the prepared Server config. --apply backs up QuizzDB outside Git before inserts.
set -euo pipefail
quizz_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
case "${1:---verify}" in
  --inspect|--verify|--apply) quizz_action="${1:---verify}" ;;
  *) echo 'Usage: scripts/seed-demo.sh [--inspect|--verify|--apply]' >&2; exit 2 ;;
esac
if [[ $# -gt 1 ]]; then echo 'Only one action is allowed.' >&2; exit 2; fi
if [[ ! -f "$quizz_root/QuizzServer/bin/QuizzServer.jar" ]]; then
  echo 'Build Server first: mvn -f QuizzServer/pom.xml package' >&2; exit 1
fi
exec env -u QUIZZ_DB_URL -u QUIZZ_DB_USER -u QUIZZ_DB_PASSWORD \
  QUIZZ_CONFIG="$quizz_root/QuizzServer/config/database.properties" \
  java -cp "$quizz_root/QuizzServer/bin/QuizzServer.jar" tools.DemoDataTool "$quizz_action"
