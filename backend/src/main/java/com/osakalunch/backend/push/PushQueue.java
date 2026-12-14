package com.osakalunch.backend.push;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.UUID;

/**
 * '다녀왔어요?' 알림을 AWS SQS 줄에 넣음 (12/14, OL-103). PUSH_QUEUE_URL이 있을 때만 켜짐 (없으면 PushJob이 지금처럼 바로 보냄).
 * 줄에 넣은 뒤의 일(꺼내서 보내기 · 실패하면 다시 · 3번 실패하면 DLQ와 메일)은 AWS 쪽 Lambda가 함 (infra/push-queue.yaml).
 * AWS 키 · 지역은 AWS SDK가 환경 변수(AWS_ACCESS_KEY_ID · AWS_SECRET_ACCESS_KEY · AWS_REGION)에서 읽음
 */
@Component
public class PushQueue {

    private static final Logger log = LoggerFactory.getLogger(PushQueue.class);

    private final String queueUrl;
    private final SqsClient sqs; // 꺼져 있으면 null

    @Autowired
    public PushQueue(@Value("${push.queue-url:}") String queueUrl) {
        this(queueUrl, queueUrl.isBlank() ? null : SqsClient.create());
    }

    PushQueue(String queueUrl, SqsClient sqs) {
        this.queueUrl = queueUrl;
        this.sqs = sqs;
    }

    public boolean enabled() {
        return sqs != null;
    }

    /** 기록 하나를 줄에 넣음. 못 넣으면 로그만 남김 (그 알림은 빠지지만, 앱을 열면 질문 카드로 물어봄) */
    public void send(UUID visitId) {
        try {
            sqs.sendMessage(SendMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .messageBody("{\"visitId\":\"" + visitId + "\"}") // Lambda(worker/src/handler.ts)가 읽는 모양
                    .build());
        } catch (SdkException e) {
            log.error("알림을 줄에 넣지 못함 {}: {}", visitId, e.getMessage());
        }
    }

    @PreDestroy
    void close() {
        if (sqs != null) sqs.close();
    }
}
