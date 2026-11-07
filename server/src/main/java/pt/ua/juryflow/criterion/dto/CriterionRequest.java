package pt.ua.juryflow.criterion.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** {@code position} is optional on create (appended) and on update (kept as is). */
public record CriterionRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("100") @Digits(integer = 3, fraction = 2)
        BigDecimal weight,
        @NotNull @DecimalMin("-9999") @DecimalMax("9999") @Digits(integer = 4, fraction = 2) BigDecimal scaleMin,
        @NotNull @DecimalMin("-9999") @DecimalMax("9999") @Digits(integer = 4, fraction = 2) BigDecimal scaleMax,
        @Min(1) Integer position) {

    @AssertTrue(message = "scaleMin must be lower than scaleMax")
    public boolean isScaleRangeValid() {
        return scaleMin == null || scaleMax == null || scaleMin.compareTo(scaleMax) < 0;
    }
}
