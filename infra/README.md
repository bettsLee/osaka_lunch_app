# infra — '다녀왔어요?' 알림 큐 (AWS)

1월 기술 과제 ④ (12/14). 서버가 보낼 알림을 SQS에 넣고, Lambda 작업자가 하나씩 서버에 보내게 합니다.
3번 실패한 메시지는 DLQ로 옮겨지고 메일로 알려 줍니다.

```
pg_cron(15분마다) → 서버 /internal/push/send-due
   → 보낼 기록을 고르고 '보냄'으로 표시 (한 트랜잭션)
   → 커밋된 뒤 Spring Event → 큐에 visitId 넣기 (PUSH_QUEUE_URL이 있을 때만. 없으면 지금처럼 바로 보냄)
SQS osaka-lunch-push → Lambda osaka-lunch-push-worker
   → 서버 /internal/push/visits/{id}/send (X-Cron-Secret)
   → 실패(서버가 잠듦 · 5xx · 시간 초과)면 6분 뒤 다시, 3번 실패하면 DLQ → 경보 → 메일
```

## 파일

| 파일 | 내용 |
| --- | --- |
| `push-queue.template.yaml` | CloudFormation 원본 (고칠 때는 이것을) |
| `push-queue.yaml` | 원본에 작업자 코드를 넣은 설치용 파일 (`cd worker && npm run template`로 만듦) |
| `../worker/src/handler.ts` | Lambda 작업자 (TypeScript), 테스트는 `handler.test.ts` |

## 설치 (한 번, 약 10분)

AWS 프로젝트 리전 ap-southeast-2(시드니), 무료 플랜 기준. 비용은 상시 무료 한도 안이라 0원 예상.

1. 콘솔 검색창에 **CloudFormation** → 스택 생성 → '새 리소스 사용' → 템플릿 파일 업로드 → `infra/push-queue.yaml`
2. 스택 이름 `osaka-lunch-push`, 파라미터
   - `AlertEmail`: 경보를 받을 메일
   - `PushCronSecret`: Render의 `PUSH_CRON_SECRET`과 같은 값 (화면에 보이지 않음)
3. 'IAM 리소스를 만들 수 있음'에 체크 → 생성. 완료되면 '출력'의 `PushQueueUrl`을 복사
4. 메일함에서 AWS Notifications 구독 확인 링크 누르기
5. IAM → 사용자 `osaka-lunch-push-sender` → 보안 자격 증명 → 액세스 키 만들기 → 바로 Render 환경 변수에 넣기 (채팅 · 노션 · 저장소에 남기지 않기)
   - `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_REGION=ap-southeast-2`, `PUSH_QUEUE_URL=<복사한 값>`
6. Render가 다시 배포되면 그때부터 큐로 보냄. 환경 변수를 지우면 예전처럼 바로 보냄

## 확인

- Lambda → `osaka-lunch-push-worker` → 모니터링 → CloudWatch 로그
- SQS → `osaka-lunch-push-dlq` → 메시지 수 0이면 정상
- DLQ에 쌓였으면: 원인을 고친 뒤 DLQ 화면의 **DLQ 재드라이브 시작**으로 원래 큐에 다시 보냄
