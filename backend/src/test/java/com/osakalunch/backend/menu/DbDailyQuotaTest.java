package com.osakalunch.backend.menu;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** DB(daily_usage 표)로 세는 하루 한도 = SPRING_DATA_REDIS_URL이 없을 때 */
@SpringBootTest
class DbDailyQuotaTest extends DailyQuotaContract {

    @Autowired JdbcTemplate db;
    @Autowired PlatformTransactionManager transactions;

    private DailyQuota quota;

    @BeforeEach
    void setUp() {
        db.update("delete from daily_usage");
        quota = new DbDailyQuota(db, transactions);
    }

    @Override
    DailyQuota quota() {
        return quota;
    }
}
