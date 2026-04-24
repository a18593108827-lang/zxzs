package com.example.hs.service;

import com.example.hs.common.ResultCode;
import com.example.hs.entity.User;
import com.example.hs.exception.BusinessException;
import com.example.hs.pay.MemberPlanCatalog;
import com.example.hs.repository.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 额度服务类，用于管理用户的每日使用额度。
 */
@Service
@RequiredArgsConstructor
public class QuotaService {

    private final UserMapper userMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter YMD = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DefaultRedisScript<Long> TRY_CONSUME_SCRIPT;

    static {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setResultType(Long.class);
        s.setScriptText("""
                local usedKey = KEYS[1]
                local totalKey = KEYS[2]
                local usersKey = KEYS[3]
                local userId = ARGV[1]
                local n = tonumber(ARGV[2])
                local cap = tonumber(ARGV[3])
                local ttl = tonumber(ARGV[4])

                local v = redis.call('INCRBY', usedKey, n)
                if v == n then
                  redis.call('EXPIRE', usedKey, ttl)
                end
                if v > cap then
                  redis.call('DECRBY', usedKey, n)
                  return 0
                end

                redis.call('INCRBY', totalKey, n)
                if redis.call('TTL', totalKey) < 0 then
                  redis.call('EXPIRE', totalKey, ttl)
                end
                redis.call('SADD', usersKey, userId)
                if redis.call('TTL', usersKey) < 0 then
                  redis.call('EXPIRE', usersKey, ttl)
                end
                return 1
                """);
        TRY_CONSUME_SCRIPT = s;
    }

    /**
     * 获取用户今日的额度使用情况。
     *
     * @param userId 用户ID
     * @return 包含日期、总额度、已用额度和剩余额度的Map
     */
    public Map<String, Object> today(Long userId) {
        String ymd = LocalDate.now(ZONE).format(YMD);
        int u = getUsed(userId, ymd);
        int total = dailyLimit(userId);
        return Map.of("ymd", ymd, "total", total, "used", u, "remain", Math.max(0, total - u));
    }

    public Map<String, Object> todaySummary() {
        String ymd = LocalDate.now(ZONE).format(YMD);
        String totalStr = stringRedisTemplate.opsForValue().get(totalKey(ymd));
        int usedTotal = totalStr == null ? 0 : safeInt(totalStr);
        Long users = stringRedisTemplate.opsForSet().size(usersKey(ymd));
        return Map.of("ymd", ymd, "users", users == null ? 0 : users, "usedTotal", usedTotal);
    }

    /**
     * 尝试消耗用户指定数量的额度。如果超过每日限额，则回滚并抛出异常。
     *
     * @param userId 用户ID
     * @param n      需要消耗的额度数量
     * @throws BusinessException 当今日额度已用尽时抛出
     */
    public void tryConsume(Long userId, int n) {
        String ymd = LocalDate.now(ZONE).format(YMD);
        int cap = dailyLimit(userId);
        long ttl = secondsToEndOfDay();

        Long r = stringRedisTemplate.execute(
                TRY_CONSUME_SCRIPT,
                List.of(usedKey(userId, ymd), totalKey(ymd), usersKey(ymd)),
                String.valueOf(userId),
                String.valueOf(n),
                String.valueOf(cap),
                String.valueOf(ttl)
        );

        if (r == null || r == 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "今日额度已用尽");
        }
    }

    /**
     * 退还用户指定数量的额度。
     *
     * @param userId 用户ID
     * @param n      需要退还的额度数量
     */
    public void refund(Long userId, int n) {
        if (n <= 0) {
            return;
        }
        String ymd = LocalDate.now(ZONE).format(YMD);
        stringRedisTemplate.opsForValue().decrement(usedKey(userId, ymd), n);
        stringRedisTemplate.opsForValue().decrement(totalKey(ymd), n);
    }

    /**
     * 获取用户的每日额度限制。
     *
     * @param userId 用户ID
     * @return 每日额度限制
     */
    private int dailyLimit(Long userId) {
        User u = userMapper.selectById(userId);
        int planId = 0;
        if (u != null && u.getPlanId() != null) {
            LocalDateTime exp = u.getPlanExpireAt();
            if (u.getPlanId() > 0 && exp != null && exp.isAfter(LocalDateTime.now(ZONE))) {
                planId = u.getPlanId();
            }
        }
        return MemberPlanCatalog.dailyQuota(planId);
    }

    private int getUsed(Long userId, String ymd) {
        String v = stringRedisTemplate.opsForValue().get(usedKey(userId, ymd));
        return v == null ? 0 : safeInt(v);
    }

    private static int safeInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private static long secondsToEndOfDay() {
        LocalDateTime now = LocalDateTime.now(ZONE);
        LocalDateTime end = now.toLocalDate().plusDays(1).atStartOfDay();
        long sec = end.atZone(ZONE).toEpochSecond() - now.atZone(ZONE).toEpochSecond();
        return Math.max(1, sec);
    }

    private static String usedKey(Long userId, String ymd) {
        return "quota:used:" + ymd + ":" + userId;
    }

    private static String totalKey(String ymd) {
        return "quota:usedTotal:" + ymd;
    }

    private static String usersKey(String ymd) {
        return "quota:users:" + ymd;
    }
}
