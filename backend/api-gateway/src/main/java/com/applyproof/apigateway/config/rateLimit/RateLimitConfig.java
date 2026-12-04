package com.applyproof.apigateway.config.rateLimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class RateLimitConfig {

    // GENERAL IP RATE LIMITER
    @Bean("generalIpRateLimiter")
    @Primary
    public RedisRateLimiter generalIpRateLimiter(
            @Value("${applyproof.rate-limit.ip.replenish-rate:20}")
            int replenishRate,

            @Value("${applyproof.rate-limit.ip.burst-capacity:40}")
            int burstCapacity
    ) {
        return new RedisRateLimiter(
                replenishRate,
                burstCapacity,
                1
        );
    }

    /*
    * OTP SEND RATE LIMITER
    * 3 requests per 5 minutes per IP
    * */
    @Bean("otpSendIpRateLimiter")
    public RedisRateLimiter otpSendIpRateLimiter() {

        return new RedisRateLimiter(
                3,
                900,
                300
        );
    }

    /*
    * OTP VERIFY RATE LIMITER
    * 5 request per 5 minutes per IP
    * */
    @Bean("otpVerifyIpRateLimiter")
    public RedisRateLimiter otpVerifyIpRateLimiter() {

        return new RedisRateLimiter(
                5,
                1500,
                300
        );

    }

    /*APPLICATION SERVICE USER RATE LIMITER*/
    @Bean("applicationUserRateLimiter")
    public RedisRateLimiter applicationUserRateLimiter(
            @Value("${applyproof.rate-limit.application.replenish-rate:5}")
            int replenishRate,

            @Value("${applyproof.rate-limit.application.burst-capacity:10}")
            int burstCapacity
    ){
        return new RedisRateLimiter(
                replenishRate,
                burstCapacity,
                1
        );
    }

    /*ANALYTICS SERVICE USER RATE LIMITER*/
    @Bean("analyticsUserRateLimiter")
    public RedisRateLimiter analyticsUserRateLimiter(
            @Value("${applyproof.rate-limit.analytics.replenish-rate:3}")
            int replenishRate,

            @Value("${applyproof.rate-limit.analytics.burst-capacity:6}")
            int burstCapacity
    ){

        return new RedisRateLimiter(
                replenishRate,
                burstCapacity,
                1
        );

    }

    /* MAIL SERVICE USER RATE LIMITER */
    @Bean("mailUserRateLimiter")
    public RedisRateLimiter mailUserRateLimiter(
            @Value("${applyproof.rate-limit.mail.replenish-rate:1}")
            int replenishRate,

            @Value("${applyproof.rate-limit.mail.burst-capacity:3}")
            int burstCapacity
    ) {
        return new RedisRateLimiter(
                replenishRate,
                burstCapacity,
                1
        );
    }
}
