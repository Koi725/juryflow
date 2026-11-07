package pt.ua.juryflow.common.error;

import org.springframework.http.HttpStatus;

/** The request is valid but not allowed in the current state of the data (rules, workflow, duplicates). */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
