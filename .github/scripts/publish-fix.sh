#!/usr/bin/env bash
# 조사 결과를 GitHub에 올림 (12/29, OL-109). error-fix.yml의 pull-request가 부름. 여기서는 AI가 돌지 않음
#   publish-fix.sh <fixed|report> <결과 폴더>
#   fixed  → fix/error-<이슈 번호> 브랜치와 PR (develop으로). 리뷰어는 저장소 주인
#   report → 보고서를 이슈 댓글로
set -euo pipefail
export LC_ALL=C.UTF-8   # 한글을 글자 수로 자르게

result="$1"
dir="$2"
run_url="$GITHUB_SERVER_URL/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID"

# 첫 줄 · 보고서 · 기계가 확인한 결과를 한 글로
write_body() {
  {
    echo "$1"
    echo
    cat "$dir/report.md"
    echo
    echo "## 자동 확인 (AI가 아니라 워크플로가 돌린 결과)"
    cat "$dir/checks.md"
    echo "- [실행 기록]($run_url)"
    echo
    echo "🤖 Generated with [Claude Code](https://claude.com/claude-code)"
  } > "$dir/body.md"
}

comment_on_issue() {
  write_body "$1"
  gh issue comment "$ISSUE" --body-file "$dir/body.md"
  gh api --silent "repos/$GITHUB_REPOSITORY/issues/$ISSUE/assignees" -f "assignees[]=$OWNER"
}

if [ "$result" != "fixed" ]; then
  comment_on_issue "코드를 고치는 PR 없이 조사 보고서만 남겨요. 아래 내용을 확인해 주세요."
  exit 0
fi

# 패치는 AI가 만든 것이라, 올리기 전에 고친 곳을 한 번 더 확인
outside=$(git apply --numstat "$dir/fix.patch" | cut -f3 | grep -v '^backend/src/' || true)
if [ -n "$outside" ]; then
  comment_on_issue "정해진 곳(backend/src) 밖을 고쳐서 PR을 만들지 않았어요. 사람이 봐야 해요."
  exit 1
fi

branch="fix/error-$ISSUE"
summary=$(head -n 1 "$dir/title.txt" 2>/dev/null | tr -d '\r' || true)
title="[에러 #$ISSUE] ${summary:0:80}"

git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git switch -c "$branch"
git apply --index "$dir/fix.patch"
# 'Fixes #번호'는 이 커밋이 main에 들어갈 때(배포될 때) 이슈를 닫음
git commit -q -F - <<EOF
$title

Fixes #$ISSUE

Co-Authored-By: Claude <noreply@anthropic.com>
EOF
git push -q origin "$branch"

write_body "운영 서버가 올린 에러 #${ISSUE}를 Claude Code가 조사해서 만든 PR이에요. **merge하기 전에 사람이 확인해 주세요.**"
if pr=$(gh pr create --base develop --head "$branch" --title "$title" --body-file "$dir/body.md"); then
  echo "PR: $pr"
  gh api --silent "repos/$GITHUB_REPOSITORY/pulls/${pr##*/}/requested_reviewers" -f "reviewers[]=$OWNER" \
    || echo "::warning::리뷰어를 지정하지 못했어요"
  # 봇이 만든 PR에서는 CI가 저절로 돌지 않아서 직접 부름
  gh workflow run backend-ci.yml --ref "$branch" || echo "::warning::Backend CI를 부르지 못했어요"
else
  comment_on_issue "고친 브랜치 \`$branch\`는 올렸는데 PR을 만들 권한이 없어요. 저장소 Settings → Actions → General에서 'Allow GitHub Actions to create and approve pull requests'를 켜 주세요. PR 만들기: $GITHUB_SERVER_URL/$GITHUB_REPOSITORY/compare/develop...$branch"
  exit 1
fi
