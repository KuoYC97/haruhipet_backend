package io.github.kuoyc97.haruhipet.redis;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

//  AI產生
@Service
public class RedisSvc {
    private final StringRedisTemplate stringRedisTemplate;

    public RedisSvc(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public void saveData(String key, String value) {
        // 寫入快取，並設定 60 秒過期
        stringRedisTemplate.opsForValue().set(key, value, Duration.ofSeconds(60));
    }

    public String getData(String key) {
        // 讀取快取
        return stringRedisTemplate.opsForValue().get(key);
    }
}
