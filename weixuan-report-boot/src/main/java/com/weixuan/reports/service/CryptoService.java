package com.weixuan.reports.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 敏感信息加密：AES-GCM，密钥由 weixuan.crypto.key 配置派生（SHA-256）。
 * 每次加密生成随机 IV，密文格式：{IV(Bytes)}{CipherText} 的 Base64，前缀 enc:。
 *
 * @author weixuan
 */
@Service
public class CryptoService {

    private static final String PREFIX = "enc:";
    private static final int IV_LEN = 12;
    private static final int TAG_BITS = 128;

    @Value("${weixuan.crypto.key:weixuan-report-change-me-in-production}")
    private String secret;

    private SecretKeySpec key() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(secret.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(digest, "AES");
    }

    /** 加密；已是密文则原样返回（幂等） */
    public String encrypt(String plain) {
        if (plain == null || plain.length() == 0) return plain;
        if (plain.startsWith(PREFIX)) return plain;
        try {
            byte[] iv = new byte[IV_LEN];
            java.security.SecureRandom random = new java.security.SecureRandom();
            random.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] enc = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(enc, 0, all, iv.length, enc.length);
            return PREFIX + Base64.getEncoder().encodeToString(all);
        } catch (Exception e) {
            throw new RuntimeException("加密失败: " + e.getMessage(), e);
        }
    }

    /** 解密；非密文原样返回 */
    public String decrypt(String text) {
        if (text == null || text.length() == 0) return text;
        if (!text.startsWith(PREFIX)) return text;
        try {
            byte[] all = Base64.getDecoder().decode(text.substring(PREFIX.length()));
            if (all.length <= IV_LEN) return "";
            byte[] iv = new byte[IV_LEN];
            System.arraycopy(all, 0, iv, 0, IV_LEN);
            byte[] enc = new byte[all.length - IV_LEN];
            System.arraycopy(all, IV_LEN, enc, 0, enc.length);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            return new String(c.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Exception e) {
            // 密钥变更或数据损坏时不阻断，返回空串
            return "";
        }
    }

    /** 是否密文 */
    public boolean isEncrypted(String text) { return text != null && text.startsWith(PREFIX); }
}
