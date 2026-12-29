# CLAUDE.md

## Project Overview
오사카에서 지금 점심 영업 중인 990엔 이하 가게를 근처에서 골라 주는 웹 앱 (2026-11-29 공개, 운영 중).
자세한 구조와 결정 이유는 README.md.

## Tech Stack
- Frontend: Next.js 15 (TypeScript) + Tailwind CSS → Vercel
- Backend: Spring Boot 4.2 (Java 17, Jackson 3) + Gradle → Render (무료 서버라 쉬면 잠듦)
- Database: Supabase PostgreSQL (RLS, 익명 로그인, pg_cron). 하루 한도 카운터는 Redis
- Batch: Python + Gemini (GitHub Actions)
- Push queue: AWS SQS + Lambda (TypeScript)

## Folder Structure
- frontend/ → Next.js project (components/ 화면, lib/ 화면 밖 로직과 테스트)
- backend/ → Spring Boot project
- batch/ → 가게 수집, AI 정리, 정답지 채점 (Python)
- worker/, infra/ → 알림 큐 작업자와 AWS 구성
- supabase/ → DB migrations (서버는 스키마를 만들거나 바꾸지 않음)
- portfolio/ → 포트폴리오 페이지(/portfolio, /portfolio/automation)의 글(content.py) · 모양(style.css). 고친 뒤 `python3 portfolio/build.py`로 frontend/public/portfolio를 다시 만듦

## Tests
- backend: `./backend/gradlew -p backend test` (PostgreSQL · Redis 필요. 환경 변수는 .github/workflows/backend-ci.yml과 같게)
- frontend: `cd frontend && npm test && npm run lint`
- worker: `cd worker && npm test`
- batch: `python3 -m unittest discover -s batch -p 'test_*.py'`
- 테스트 이름은 한국어로, 무엇이 되어야 하는지 그대로 씀. 외부 서비스(Gemini, 구글, 푸시, GitHub)만 가짜로 바꾸고 DB는 실제로

## Error Handling (backend)
- 사용자가 잘못 보낸 값은 Bean Validation 또는 ResponseStatusException으로 400, 없는 것(남의 것 포함)은 404, 겹치면 409, 한도를 넘으면 429
- 처리하지 못한 에러(500)는 ErrorReporter가 GitHub 이슈로 올리고, error-fix.yml이 Claude Code로 조사해서 고침 PR을 만듦. merge는 사람이 함

## Public Repository
- 로그 · 이슈 · PR · 테스트에 사용자 정보, 위치, 실제 가게 이름과 메뉴 글, 키를 쓰지 않음 (기록에는 숫자만)
- 구글 지도 · Gemini 그라운딩 답은 저장하지 않음 (약관). 핫페퍼 데이터는 24시간 안에 갱신

## Branch Strategy
- main: production (no direct commits)
- develop: integration branch
- feature/OL-{issue}-{name}: feature branches
- fix/error-{issue}: 에러 이슈에서 자동으로 만든 고침 브랜치

## Code Rules
- Commit message: [OL-number] description
- PR title: [OL-number] description
- Comments: written in Korean
- Env vars: add keys only to .env.example (never commit values)

## Completion Checklist
After all work is done:
1. Commit to feature/OL-{issue} branch
2. Create PR with:
   ```
   gh pr create --base develop \
     --title "[OL-issue] title" \
     --body "summary of changes"
   ```

## References
- Jira board: https://lsk941017.atlassian.net/jira/software/projects/OL/boards/1
- GitHub: https://github.com/bettsLee/osaka_lunch_app

---

## AI Coding Guidelines

Behavioral guidelines to reduce common LLM coding mistakes.

**Tradeoff:** These guidelines bias toward caution over speed. For trivial tasks, use judgment.

### 1. Think Before Coding

**Don't assume. Don't hide confusion. Surface tradeoffs.**

Before implementing:
- State your assumptions explicitly. If uncertain, ask.
- If multiple interpretations exist, present them - don't pick silently.
- If a simpler approach exists, say so. Push back when warranted.
- If something is unclear, stop. Name what's confusing. Ask.

### 2. Simplicity First

**Minimum code that solves the problem. Nothing speculative.**

- No features beyond what was asked.
- No abstractions for single-use code.
- No "flexibility" or "configurability" that wasn't requested.
- No error handling for impossible scenarios.
- If you write 200 lines and it could be 50, rewrite it.

Ask yourself: "Would a senior engineer say this is overcomplicated?" If yes, simplify.

### 3. Surgical Changes

**Touch only what you must. Clean up only your own mess.**

When editing existing code:
- Don't "improve" adjacent code, comments, or formatting.
- Don't refactor things that aren't broken.
- Match existing style, even if you'd do it differently.
- If you notice unrelated dead code, mention it - don't delete it.

When your changes create orphans:
- Remove imports/variables/functions that YOUR changes made unused.
- Don't remove pre-existing dead code unless asked.

The test: Every changed line should trace directly to the user's request.

### 4. Goal-Driven Execution

**Define success criteria. Loop until verified.**

Transform tasks into verifiable goals:
- "Add validation" → "Write tests for invalid inputs, then make them pass"
- "Fix the bug" → "Write a test that reproduces it, then make it pass"
- "Refactor X" → "Ensure tests pass before and after"

For multi-step tasks, state a brief plan:
```
1. [Step] → verify: [check]
2. [Step] → verify: [check]
3. [Step] → verify: [check]
```

Strong success criteria let you loop independently. Weak criteria ("make it work") require constant clarification.

---

**These guidelines are working if:** fewer unnecessary changes in diffs, fewer rewrites due to overcomplication, and clarifying questions come before implementation rather than after mistakes.
