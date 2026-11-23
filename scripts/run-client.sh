#!/usr/bin/env bash
set -euo pipefail
quizz_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$quizz_root"
unset QUIZZ_CONFIG QUIZZ_DB_URL QUIZZ_DB_USER QUIZZ_DB_PASSWORD JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS _JAVA_OPTIONS
exec java -Xmx256m -jar "$quizz_root/QuizzClient/bin/QuizzClient.jar"
