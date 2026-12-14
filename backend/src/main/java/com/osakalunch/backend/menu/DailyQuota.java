package com.osakalunch.backend.menu;

import java.time.LocalDate;

/**
 * 대표 메뉴 · 손님 사진의 하루 한도 (11/24 OL-93, 12/14 OL-102).
 * 세는 곳은 둘: DB(DbDailyQuota) 또는 Redis(RedisDailyQuota). 어느 쪽을 쓸지는 DailyQuotaConfig가 SPRING_DATA_REDIS_URL을 보고 고름.
 * 컨트롤러는 이 약속만 알아서, 세는 곳이 바뀌어도 고칠 게 없음
 */
public interface DailyQuota {

    /** 그날 남은 수 안에서 최대 want만큼 잡고, 잡은 수를 돌려줌. 셀 수 없으면 0 (돈이 나가지 않는 쪽으로) */
    int take(LocalDate day, String kind, int want, int limit);

    /** 잡았다가 쓰지 않은 수를 그날 한도에 돌려줌 */
    void giveBack(LocalDate day, String kind, int n);
}
