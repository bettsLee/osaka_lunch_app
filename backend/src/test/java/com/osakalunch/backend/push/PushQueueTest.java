package com.osakalunch.backend.push;

import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SQS에 넣는 메시지 모양 = Lambda(worker/src/handler.ts)가 읽는 모양 */
class PushQueueTest {

    static final String URL = "https://sqs.ap-southeast-2.amazonaws.com/123456789012/osaka-lunch-push";

    @Test
    void 주소가_없으면_꺼짐() {
        assertThat(new PushQueue("").enabled()).isFalse();
    }

    @Test
    void 기록_ID를_JSON으로_줄에_넣음() {
        SqsClient sqs = mock(SqsClient.class);
        UUID id = UUID.fromString("11111111-2222-3333-4444-555555555555");
        PushQueue queue = new PushQueue(URL, sqs);

        assertThat(queue.enabled()).isTrue();
        queue.send(id);

        verify(sqs).sendMessage(SendMessageRequest.builder().queueUrl(URL)
                .messageBody("{\"visitId\":\"11111111-2222-3333-4444-555555555555\"}").build());
    }

    @Test
    void 줄에_넣지_못해도_오류를_던지지_않음() {
        SqsClient sqs = mock(SqsClient.class);
        when(sqs.sendMessage(any(SendMessageRequest.class))).thenThrow(SdkClientException.create("down"));
        assertThatCode(() -> new PushQueue(URL, sqs).send(UUID.randomUUID())).doesNotThrowAnyException();
    }
}
