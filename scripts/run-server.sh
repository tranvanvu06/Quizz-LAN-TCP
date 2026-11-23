#!/usr/bin/env bash
set -euo pipefail
quizz_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$quizz_root"
unset QUIZZ_DB_URL QUIZZ_DB_USER QUIZZ_DB_PASSWORD JAVA_TOOL_OPTIONS JDK_JAVA_OPTIONS _JAVA_OPTIONS
export QUIZZ_CONFIG="$quizz_root/QuizzServer/config/database.properties"
exec java -Xmx512m -jar "$quizz_root/QuizzServer/bin/QuizzServer.jar"
