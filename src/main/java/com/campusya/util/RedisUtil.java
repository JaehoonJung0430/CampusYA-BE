package com.campusya.util;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class RedisUtil {

    private final StringRedisTemplate redisTemplate;

    public String getData(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    public void setData(String key, String value, long durationMinutes) {
        redisTemplate.opsForValue().set(key, value, Duration.ofMinutes(durationMinutes));
    }

    public void deleteData(String key) {
        redisTemplate.delete(key);
    }
}