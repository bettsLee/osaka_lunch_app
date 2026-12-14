package com.osakalunch.backend.menu;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 하루 한도의 약속 (12/14, OL-102). DB로 세든 Redis로 세든 같은 결과가 나와야 함.
 * DbDailyQuotaTest · RedisDailyQuotaTest가 이 시험을 그대로 물려받아 돌림
 */
abstract class DailyQuotaContract {

    static final LocalDate DAY = LocalDate.of(2026, 12, 14);

    /** 시험마다 비어 있는 카운터 */
    abstract DailyQuota quota();

    @Test
    void 남은_만큼만_잡고_다_쓰면_0() {
        assertThat(quota().take(DAY, "menu_hint", 1, 2)).isEqualTo(1);
        assertThat(quota().take(DAY, "menu_hint", 1, 2)).isEqualTo(1);
        assertThat(quota().take(DAY, "menu_hint", 1, 2)).isZero();
    }

    @Test
    void 여러_개를_원하면_남은_수까지만() {
        assertThat(quota().take(DAY, "place_photos", 6, 7)).isEqualTo(6);
        assertThat(quota().take(DAY, "place_photos", 6, 7)).isEqualTo(1);
    }

    @Test
    void 한도가_0이면_잡지_않음() {
        assertThat(quota().take(DAY, "menu_hint", 1, 0)).isZero();
    }

    @Test
    void 날짜와_종류마다_따로_셈() {
        assertThat(quota().take(DAY, "menu_hint", 1, 1)).isEqualTo(1);
        assertThat(quota().take(DAY, "place_photos", 1, 1)).isEqualTo(1);
        assertThat(quota().take(DAY.plusDays(1), "menu_hint", 1, 1)).isEqualTo(1);
        assertThat(quota().take(DAY, "menu_hint", 1, 1)).isZero();
    }

    @Test
    void 돌려준_만큼_다시_잡을_수_있음() {
        assertThat(quota().take(DAY, "place_photos", 3, 3)).isEqualTo(3);
        quota().giveBack(DAY, "place_photos", 2);
        assertThat(quota().take(DAY, "place_photos", 3, 3)).isEqualTo(2);
    }

    @Test
    void 너무_많이_돌려줘도_0_아래로_내려가지_않음() {
        assertThat(quota().take(DAY, "place_photos", 1, 3)).isEqualTo(1);
        quota().giveBack(DAY, "place_photos", 5);
        assertThat(quota().take(DAY, "place_photos", 9, 3)).isEqualTo(3);
    }

    @Test
    void 동시에_와도_한도를_넘지_않음() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < 40; i++) calls.add(() -> quota().take(DAY, "menu_hint", 1, 10));
            int got = 0;
            for (Future<Integer> f : pool.invokeAll(calls)) got += f.get();
            assertThat(got).isEqualTo(10);
        } finally {
            pool.shutdown();
        }
    }
}
