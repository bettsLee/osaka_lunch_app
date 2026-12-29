#!/usr/bin/env bash
# Claude Code가 고친 것을 기계가 다시 확인 (12/29, OL-109). error-fix.yml의 investigate가 부름
#  1) 새 테스트가 '고치기 전 코드'에서 실패하는지 = 에러를 정말 재현했는지
#  2) 고친 뒤 전체 테스트가 통과하는지
# 남기는 것: error-fix/fix.patch(고친 것), error-fix/checks.md(확인 결과), result=fixed|report
set -euo pipefail

GRADLE="${GRADLE:-./backend/gradlew}"
OUT=error-fix
RESULTS=backend/build/test-results/test

finish() {
  echo "result=$1" >> "${GITHUB_OUTPUT:-/dev/stdout}"
  cat "$OUT/checks.md"
  exit 0
}

# 테스트를 돌리고 '돌린 수 실패한 수'를 남김. 컴파일이 안 되면 0 0
run_tests() {
  rm -rf "$RESULTS"
  "$GRADLE" -p backend test "$@" > "$OUT/test.log" 2>&1 || true
  python3 - "$RESULTS" <<'PY'
import glob, sys, xml.etree.ElementTree as ET
suites = [ET.parse(p).getroot() for p in glob.glob(sys.argv[1] + '/*.xml')]
print(sum(int(s.get('tests')) for s in suites), sum(int(s.get('failures')) + int(s.get('errors')) for s in suites))
PY
}

if [ ! -s "$OUT/report.md" ]; then
  echo "::error title=조사 실패::보고서가 없어요. 위 Claude Code 단계의 기록을 확인해 주세요"
  exit 1
fi

git add -A -- backend/src
git diff --cached --binary > "$OUT/fix.patch"
if git diff --cached --quiet -- backend/src/main; then
  echo "- 고친 코드 없음 (보고서만)" > "$OUT/checks.md"
  finish report
fi

# 1) 고친 코드만 잠깐 되돌리고, 바뀐 테스트만 돌림
git diff --cached --binary -- backend/src/main > "$OUT/main.patch"
only=()
while IFS= read -r file; do
  class=${file#backend/src/test/java/}
  class=${class%.java}
  only+=(--tests "${class//\//.}")
done < <(git diff --cached --name-only --diff-filter=AM -- backend/src/test | grep 'Test\.java$' || true)

reproduced="⚠️ 재현 테스트가 없음"
if [ ${#only[@]} -gt 0 ]; then
  git apply -R --index "$OUT/main.patch"
  read -r total failed < <(run_tests "${only[@]}")
  git apply --index "$OUT/main.patch"
  if [ "$failed" -gt 0 ]; then
    reproduced="✅ 고치기 전 코드에서 실패함 (${failed}개)"
  elif [ "$total" -eq 0 ]; then
    reproduced="⚠️ 고치기 전 코드에서는 테스트가 컴파일되지 않아 확인 못 함"
  else
    reproduced="⚠️ 고치기 전 코드에서도 통과함 → 재현한 것이 아닐 수 있음"
  fi
fi

# 2) 고친 코드로 전체 테스트
read -r total failed < <(run_tests)
{
  echo "- 재현 테스트: $reproduced"
  if [ "$total" -gt 0 ] && [ "$failed" -eq 0 ]; then
    echo "- 전체 테스트: ✅ ${total}개 모두 통과"
  else
    echo "- 전체 테스트: ❌ ${total}개 중 ${failed}개 실패 (0개면 컴파일 실패)"
  fi
} > "$OUT/checks.md"

if [ "$total" -gt 0 ] && [ "$failed" -eq 0 ]; then finish fixed; fi
finish report
