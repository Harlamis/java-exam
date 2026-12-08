package com.harlamis.dto;

import com.harlamis.validation.ValidAmountRange;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@ValidAmountRange
public record OrderSearchRequest(
        @NotNull BigDecimal minAmount, @NotNull BigDecimal maxAmount) {}
