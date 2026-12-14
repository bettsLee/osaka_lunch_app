package com.osakalunch.backend.menu;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;

/**
 * 대표 메뉴 · 손님 사진의 하루 한도 (11/24, OL-93). 쓴 수를 DB(daily_usage)에 세서 서버가 다시 켜져도 이어서 셈.
 * 요청이 동시에 와도 그날 줄을 잠그고 세서 한도를 넘지 않음.
 * 12/14 (OL-102): SPRING_DATA_REDIS_URL이 없을 때 쓰는 쪽 (DailyQuotaConfig가 고름)
 */
public class DbDailyQuota implements DailyQuota {

    private static final Logger log = LoggerFactory.getLogger(DbDailyQuota.class);

    private final JdbcTemplate db;
    private final TransactionTemplate tx;

    public DbDailyQuota(JdbcTemplate db, PlatformTransactionManager transactions) {
        this.db = db;
        this.tx = new TransactionTemplate(transactions);
    }

    @Override
    public int take(LocalDate day, String kind, int want, int limit) {
        try {
            Integer got = tx.execute(status -> {
                db.update("insert into daily_usage (day, kind, used) values (?, ?, 0) on conflict do nothing", day, kind);
                Integer used = db.queryForObject("select used from daily_usage where day = ? and kind = ? for update", Integer.class, day, kind);
                int n = Math.max(0, Math.min(want, limit - (used == null ? 0 : used)));
                if (n > 0) db.update("update daily_usage set used = used + ? where day = ? and kind = ?", n, day, kind);
                return n;
            });
            return got == null ? 0 : got;
        } catch (RuntimeException e) {
            log.warn("하루 한도를 세지 못해 막음 ({}): {}", kind, e.getMessage());
            return 0;
        }
    }

    @Override
    public void giveBack(LocalDate day, String kind, int n) {
        if (n <= 0) return;
        try {
            db.update("update daily_usage set used = greatest(0, used - ?) where day = ? and kind = ?", n, day, kind);
        } catch (RuntimeException e) {
            log.warn("하루 한도를 돌려주지 못함 ({}): {}", kind, e.getMessage());
        }
    }
}
