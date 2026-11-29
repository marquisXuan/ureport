package com.weixuan.reports.service;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

/**
 * 预览临时缓存，替代 console 的 TempObjectCache。
 *
 * 原实现通过 RequestHolder(ThreadLocal) 取 sessionId，耦合 Servlet；
 * 这里改为显式传入 scope（由 Controller 从 HttpSession getId 得到），Service 本身零 Servlet 依赖。
 * 保留原有策略：每 scope 最多 3 个对象，5 分钟过期。
 *
 * @author weixuan
 */
@Service
public class PreviewCacheService {
    private static final int MAX_ITEM = 3;
    private static final long EXPIRE_MS = 300000L; // 5 分钟

    /** scope -> 对象表 */
    private final ConcurrentHashMap<String, Bucket> scopes = new ConcurrentHashMap<String, Bucket>();

    public void put(String scope, String key, Object obj) {
        if (scope == null) scope = "__global__";
        Bucket bucket = scopes.get(scope);
        if (bucket == null) {
            scopes.putIfAbsent(scope, new Bucket());
            bucket = scopes.get(scope);
        }
        bucket.put(key, obj);
    }

    public Object get(String scope, String key) {
        if (scope == null) scope = "__global__";
        Bucket bucket = scopes.get(scope);
        return bucket == null ? null : bucket.get(key);
    }

    public Object remove(String scope, String key) {
        if (scope == null) scope = "__global__";
        Bucket bucket = scopes.get(scope);
        return bucket == null ? null : bucket.remove(key);
    }

    public void clear(String scope) {
        if (scope == null) scope = "__global__";
        scopes.remove(scope);
    }

    private static class Bucket {
        private final Map<String, Entry> map = new LinkedHashMap<String, Entry>();
        private long lastAccess = System.currentTimeMillis();

        synchronized void put(String key, Object obj) {
            sweepExpired();
            lastAccess = System.currentTimeMillis();
            map.remove(key);
            if (map.size() >= MAX_ITEM) {
                // 移除最早插入的一个
                Iterator<String> it = map.keySet().iterator();
                if (it.hasNext()) it.next();
                it.remove();
            }
            map.put(key, new Entry(obj));
        }

        synchronized Object get(String key) {
            lastAccess = System.currentTimeMillis();
            Entry e = map.get(key);
            return e == null ? null : e.value;
        }

        synchronized Object remove(String key) {
            lastAccess = System.currentTimeMillis();
            Entry e = map.remove(key);
            return e == null ? null : e.value;
        }

        private void sweepExpired() {
            long now = System.currentTimeMillis();
            if (now - lastAccess >= EXPIRE_MS) {
                map.clear();
                lastAccess = now;
            }
        }
    }

    private static class Entry {
        final Object value;
        final long time = System.currentTimeMillis();

        Entry(Object value) {
            this.value = value;
        }
    }
}
