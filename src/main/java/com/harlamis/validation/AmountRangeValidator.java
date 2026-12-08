package com.harlamis.validation;

import com.harlamis.dto.OrderSearchRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class AmountRangeValidator implements ConstraintValidator<ValidAmountRange, OrderSearchRequest> {
    @Override
    public boolean isValid(OrderSearchRequest orderSearchRequest, ConstraintValidatorContext context) {
        if (orderSearchRequest == null
                || orderSearchRequest.minAmount() == null
                || orderSearchRequest.maxAmount() == null) {
            return true;
        }
        if (!(orderSearchRequest.minAmount().compareTo(orderSearchRequest.maxAmount()) <= 0)) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("maxAmount")
                    .addConstraintViolation();
            return false;
        }
        return true;
    }
}
