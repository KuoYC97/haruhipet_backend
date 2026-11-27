package io.github.kuoyc97.haruhipet.core.graphql;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 列表查詢白名單：filters 可使用此欄位。標在 XxxQry 或其父類別的欄位上；關聯欄位（@ManyToOne）以 value
 * 指定子欄位，例：{@code @Filterable("name")} 對應 "member.name"。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Filterable {
    /** 關聯欄位的子欄位名稱；一般欄位留空 */
    String value() default "";
}
