package com.weixuan.reports.config;

import java.awt.Font;
import java.text.SimpleDateFormat;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.weixuan.reports.definition.CellStyle;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Jackson 配置
 *
 * <p>core 的 CellStyle 用的是 codehaus Jackson 1.x 的 @JsonIgnore 标注 getFont()，
 * 而 Spring Boot 使用 Jackson 2.x，无法识别旧注解，导致序列化 java.awt.Font 的平台 peer 报错。
 * 这里用 MixIn 为 getFont() 加上 Jackson 2 的 @JsonIgnore，并统一 NON_NULL 与日期格式，
 * 对齐原 console WriteJsonServletAction 的行为。</p>
 *
 * @author weixuan
 */
@Configuration
public class JacksonConfig {

    /** MixIn：忽略 CellStyle.getFont()（java.awt.Font 不可序列化） */
    public abstract static class CellStyleMixIn {
        @JsonIgnore
        public abstract Font getFont();
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> {
            builder.mixIn(CellStyle.class, CellStyleMixIn.class);
            builder.serializationInclusion(JsonInclude.Include.NON_NULL);
            builder.dateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));
            // 其他 core 定义类同样用了 codehaus 注解，统一忽略未知 getter 报错
            builder.featuresToDisable(
                com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS
            );
        };
    }
}
