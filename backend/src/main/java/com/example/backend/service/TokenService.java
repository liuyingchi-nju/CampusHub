package com.example.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.example.backend.exception.BusinessException;

/**
 * 无状态签名令牌服务。
 */
@Service
public class TokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = ".";
    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Shanghai");

    private final byte[] secret;
    private final long expirationSeconds;

    /**
     * 创建令牌服务。
     *
     * @param secret 签名密钥
     * @param expirationSeconds 有效秒数
     */
    public TokenService(
            @Value("${app.token.secret}") String secret,
            @Value("${app.token.expiration-seconds:604800}") long expirationSeconds) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
    }

    /**
     * 为用户签发访问令牌。
     *
     * @param userId 用户 ID
     * @return 令牌及过期时间
     */
    public IssuedToken issue(Long userId) {
        long expiresAt = Instant.now().getEpochSecond() + expirationSeconds;
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString((userId + ":" + expiresAt).getBytes(StandardCharsets.UTF_8));
        String signature = sign(payload);
        return new IssuedToken(
                payload + SEPARATOR + signature,
                LocalDateTime.ofInstant(Instant.ofEpochSecond(expiresAt), ZONE_ID));
    }

    /**
     * 校验令牌并返回用户 ID。
     *
     * @param token 访问令牌
     * @return 用户 ID
     */
    public Long verify(String token) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "缺少访问令牌");
        }
        String[] parts = token.split("\\" + SEPARATOR, 2);
        if (parts.length != 2) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "访问令牌格式错误");
        }
        String expected = sign(parts[0]);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "访问令牌无效");
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            String[] claims = decoded.split(":", 2);
            Long userId = Long.valueOf(claims[0]);
            long expiresAt = Long.parseLong(claims[1]);
            if (Instant.now().getEpochSecond() >= expiresAt) {
                throw new BusinessException(HttpStatus.UNAUTHORIZED, "访问令牌已过期");
            }
            return userId;
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "访问令牌无效");
        }
    }

    /**
     * 计算 HMAC-SHA256 签名。
     *
     * @param payload 待签名内容
     * @return Base64URL 签名
     */
    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("令牌签名失败", exception);
        }
    }

    /**
     * 已签发令牌信息。
     *
     * @param token 令牌
     * @param expiresAt 过期时间
     */
    public record IssuedToken(String token, LocalDateTime expiresAt) {
    }
}
