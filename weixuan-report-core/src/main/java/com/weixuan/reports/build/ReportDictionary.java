package com.weixuan.reports.build;

import java.util.Map;
import java.util.Set;

/**
 * 报表渲染时使用的字典。
 *
 * <p>字段上的 {@code dict} 决定用哪本：写了编码就用那本，写 {@code none} 就不用，
 * 没写时只有字段名出现在 {@link #codes()} 里才替换。</p>
 */
public interface ReportDictionary {

    /** 已经配置的字典编码。 */
    Set<String> codes();

    /**
     * 一本字典的编码到名称。
     *
     * @return 没有条目时返回空 Map，不返回 null
     */
    Map<String, String> labels(String dictCode, Map<String, Object> parameters);
}
