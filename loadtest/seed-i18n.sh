#!/usr/bin/env bash
# 일본어 번역 한 건을 로컬 DB에 넣음. 버전 = ko.json SHA-256 앞 16자리 + "-p" + 지시문 버전 (서버 TranslationService와 같은 규칙)
# 사용: DATABASE_URL=postgresql://... ./seed-i18n.sh
set -euo pipefail
cd "$(dirname "$0")"
KO=../frontend/public/i18n/ko.json
PROMPT=$(grep -o 'PROMPT_VERSION = "[0-9]*"' ../backend/src/main/java/com/osakalunch/backend/i18n/Translator.java | grep -o '[0-9]*')
V="$(sha256sum "$KO" | cut -c1-16)-p${PROMPT}"
# 내용은 원문을 그대로 넣음 (번역 품질이 아니라 'DB에서 읽어 돌려주는 속도'를 재는 것이라)
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -v v="$V" -v m="$(cat "$KO")" <<'SQL'
insert into translations (id, lang, version, messages, model)
values ('ja:' || :'v', 'ja', :'v', :'m', 'loadtest') on conflict (id) do nothing;
SQL
echo "ja:$V"
