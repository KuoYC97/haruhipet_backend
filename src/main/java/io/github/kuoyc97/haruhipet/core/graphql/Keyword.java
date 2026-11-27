package io.github.kuoyc97.haruhipet.core.graphql;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 列表查詢白名單：搜尋框（keyword）比對此欄位，多個欄位任一包含關鍵字即符合（不分大小寫）。標在 XxxQry 或其父類別的欄位上；關聯欄位（@ManyToOne）以 value
 * 指定子欄位，例：{@code @Keyword("name")} 對應 "member.name"。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Keyword {
    /** 關聯欄位的子欄位名稱；一般欄位留空 */
    String value() default "";
}
