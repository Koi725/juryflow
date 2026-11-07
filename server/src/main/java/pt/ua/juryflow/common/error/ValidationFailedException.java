package pt.ua.juryflow.common.error;

import java.util.List;
import org.springframework.http.HttpStatus;

/** A business-level validation failure that points at fields, like bean validation does. */
public class ValidationFailedException extends ApiException {

    private final List<ApiError.FieldViolation> violations;

    public ValidationFailedException(String field, String message) {
        this(List.of(new ApiError.FieldViolation(field, message)));
    }

    public ValidationFailedException(List<ApiError.FieldViolation> violations) {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Validation failed");
        this.violations = List.copyOf(violations);
    }

    public List<ApiError.FieldViolation> getViolations() {
        return violations;
    }
}
