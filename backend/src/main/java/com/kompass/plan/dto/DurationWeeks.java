package com.kompass.plan.dto;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/** 계획 기간은 4주, 12주, 20주 중 하나다. null은 {@code @NotNull}이 맡는다. */
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DurationWeeks.Validator.class)
public @interface DurationWeeks {

	String REASON = "4주, 12주, 20주 중에서 골라 주세요";

	String message() default REASON;

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

	/** 허용하는 주 수인지 본다. */
	class Validator implements ConstraintValidator<DurationWeeks, Integer> {

		private static final Set<Integer> ALLOWED = Set.of(4, 12, 20);

		@Override
		public boolean isValid(Integer value, ConstraintValidatorContext context) {
			return value == null || ALLOWED.contains(value);
		}

	}

}
