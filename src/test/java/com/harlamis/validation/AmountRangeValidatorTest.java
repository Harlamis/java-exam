package com.harlamis.validation;

import com.harlamis.dto.OrderSearchRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AmountRangeValidatorTest {
    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void amountRangeValidator_minGreaterThanMax_oneViolationOnMaxAmount() {
        OrderSearchRequest request = new OrderSearchRequest(new BigDecimal(100), new BigDecimal(50));

        var violations = validator.validate(request);

        assertThat(violations).hasSize(1);

        assertThat(violations).extracting(v -> v.getPropertyPath().toString()).contains("maxAmount");
    }

    @Test
    void amountRangeValidator_nullMin_onlyNotNullViolation() {
        OrderSearchRequest request = new OrderSearchRequest(null, new BigDecimal(50));

        var violations = validator.validate(request);

        assertThat(violations)
                .hasSize(1)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("minAmount");
    }
}
