#!/usr/bin/env bash
# Kendi admin şifrenizi güvenli biçimde belirler: şifre yalnızca gizli (echo'suz) bir
# terminal istemiyle okunur, hiçbir komut satırı argümanı, ortam değişkeni dökümü veya
# log satırı olarak görünmez; shell geçmişine (history) asla yazılmaz.
#
# Kullanım: backend/ klasöründeyken
#   ./scripts/set-password.sh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
PROJECT_ROOT="$(cd "$BACKEND_DIR/.." && pwd)"
ENV_FILE="$PROJECT_ROOT/.env"

JAVA_HOME_CANDIDATE="${JAVA_HOME:-/opt/homebrew/Cellar/openjdk@21/21.0.13.1/libexec/openjdk.jdk/Contents/Home}"
if [ ! -x "$JAVA_HOME_CANDIDATE/bin/java" ]; then
  echo "Hata: JDK 21 bulunamadı ($JAVA_HOME_CANDIDATE). JAVA_HOME ortam değişkenini kendiniz ayarlayıp tekrar deneyin." >&2
  exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
  echo "Hata: $ENV_FILE bulunamadı. Önce 'cp .env.example .env' çalıştırın." >&2
  exit 1
fi

cd "$BACKEND_DIR"

echo "Derleniyor..."
JAVA_HOME="$JAVA_HOME_CANDIDATE" ./mvnw -q compile

CP_FILE="$(mktemp)"
trap 'rm -f "$CP_FILE"' EXIT
JAVA_HOME="$JAVA_HOME_CANDIDATE" ./mvnw -q dependency:build-classpath -Dmdep.outputFile="$CP_FILE"
RUNTIME_CP="target/classes:$(cat "$CP_FILE")"

# Şifre yalnızca interaktif, gizli bir terminal isteminde okunur — hiçbir yerde komut
# satırı argümanı veya ortam değişkeni olarak yer almaz.
read -r -s -p "Yeni admin şifresi: " PASSWORD_1
echo
read -r -s -p "Şifreyi tekrar girin: " PASSWORD_2
echo

if [ "$PASSWORD_1" != "$PASSWORD_2" ]; then
  echo "Hata: şifreler eşleşmiyor." >&2
  exit 1
fi

if [ -z "$PASSWORD_1" ]; then
  echo "Hata: şifre boş olamaz." >&2
  exit 1
fi

# Şifre, process argümanı değil, bir stdin pipe'ı (here-string) ile aktarılır.
HASH="$("$JAVA_HOME_CANDIDATE/bin/java" -cp "$RUNTIME_CP" com.careerpilot.security.tools.GeneratePasswordHash <<< "$PASSWORD_1")"
unset PASSWORD_1 PASSWORD_2

if [ -z "$HASH" ]; then
  echo "Hata: özet üretilemedi." >&2
  exit 1
fi

python3 - "$ENV_FILE" <<PYEOF
import re
import sys

env_path = sys.argv[1]
new_hash = """$HASH"""

with open(env_path) as f:
    content = f.read()

replacement = f"APP_AUTH_PASSWORD_HASH='{new_hash}'"
if re.search(r"^APP_AUTH_PASSWORD_HASH=.*$", content, flags=re.MULTILINE):
    content = re.sub(r"^APP_AUTH_PASSWORD_HASH=.*$", replacement, content, flags=re.MULTILINE)
else:
    content = content.rstrip("\n") + "\n" + replacement + "\n"

with open(env_path, "w") as f:
    f.write(content)
PYEOF

unset HASH

echo "Şifre güncellendi: $ENV_FILE içindeki APP_AUTH_PASSWORD_HASH yeni değere ayarlandı."
echo "Değişikliğin etkili olması için backend'i yeniden başlatın:"
echo "  docker compose up -d --build backend"
