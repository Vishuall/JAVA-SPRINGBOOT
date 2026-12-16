package com.trading.backend.market;

import java.math.BigDecimal;

/** In-process notification that a symbol's price changed. */
public record PriceTick(String symbol, BigDecimal price) { }
