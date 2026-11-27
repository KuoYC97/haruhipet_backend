package io.github.kuoyc97.haruhipet.svcorder;

import java.math.BigDecimal;

/** 查建議價回應，查無時 price 為 null；unit、unitQty 為加價服務命中級距的計價單位，基本服務、固定價與查無時為 null。 */
public record SuggestPrice(BigDecimal price, String unit, BigDecimal unitQty) {}
