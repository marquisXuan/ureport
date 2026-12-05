package com.weixuan.reports.config;

import java.awt.Font;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Map;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.weixuan.reports.Range;
import com.weixuan.reports.definition.BlankCellInfo;
import com.weixuan.reports.definition.CellDefinition;
import com.weixuan.reports.definition.CellStyle;
import com.weixuan.reports.expression.model.Expression;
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

    /**
     * MixIn：忽略 CellDefinition 的内部导航属性。
     * core 用 codehaus（Jackson 1.x）的 @JsonIgnore 标注这些 getter，Spring Boot 的 Jackson 2.x 无法识别；
     * 若原样序列化，leftParentCell/topParentCell/子格列表会互相递归展开，
     * 设计器加载报表时响应体积会膨胀到数百 MB，导致浏览器解析失败、画布空白。
     * 前端只需要 leftParentCellName/topParentCellName，不需要这些对象引用。
     */
    public abstract static class CellDefinitionMixIn {
        @JsonIgnore
        public abstract CellDefinition getLeftParentCell();
        @JsonIgnore
        public abstract CellDefinition getTopParentCell();
        @JsonIgnore
        public abstract List<CellDefinition> getRowChildrenCells();
        @JsonIgnore
        public abstract List<CellDefinition> getColumnChildrenCells();
        @JsonIgnore
        public abstract Range getDuplicateRange();
        @JsonIgnore
        public abstract List<String> getIncreaseSpanCellNames();
        @JsonIgnore
        public abstract Map<String, BlankCellInfo> getNewBlankCellsMap();
        @JsonIgnore
        public abstract List<String> getNewCellNames();
        @JsonIgnore
        public abstract Expression getLinkUrlExpression();
    }

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> {
            builder.mixIn(CellStyle.class, CellStyleMixIn.class);
            builder.mixIn(CellDefinition.class, CellDefinitionMixIn.class);
            builder.serializationInclusion(JsonInclude.Include.NON_NULL);
            builder.dateFormat(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss"));
            // 其他 core 定义类同样用了 codehaus 注解，统一忽略未知 getter 报错
            builder.featuresToDisable(
                com.fasterxml.jackson.databind.SerializationFeature.FAIL_ON_EMPTY_BEANS
            );
        };
    }
}
