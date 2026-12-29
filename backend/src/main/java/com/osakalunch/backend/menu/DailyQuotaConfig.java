package com.osakalunch.backend.menu;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;

/** 하루 한도를 어디서 셀지 고름 (12/14, OL-102). SPRING_DATA_REDIS_URL이 있으면 Redis, 없으면 지금처럼 DB */
@Configuration
class DailyQuotaConfig {

    private static final Logger log = LoggerFactory.getLogger(DailyQuotaConfig.class);

    @Bean
    DailyQuota dailyQuota(@Value("${spring.data.redis.url:}") String redisUrl, ObjectProvider<StringRedisTemplate> redis,
                          JdbcTemplate db, PlatformTransactionManager transactions) {
        if (redisUrl.isBlank()) {
            log.info("하루 한도: DB로 셈");
            return new DbDailyQuota(db, transactions);
        }
        log.info("하루 한도: Redis로 셈");
        return new RedisDailyQuota(redis.getObject());
    }

    /** 서버가 켜지자마자 Redis에 연결해 둠. 뒤에서 하니까 서버가 켜지는 시간은 그대로 (12/29, OL-110) */
    @Bean
    ApplicationRunner connectRedisAhead(DailyQuota quota) {
        return args -> {
            if (quota instanceof RedisDailyQuota redis) redis.connectInBackground();
        };
    }
}
