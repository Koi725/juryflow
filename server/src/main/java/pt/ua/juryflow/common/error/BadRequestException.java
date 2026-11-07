package pt.ua.juryflow.common.error;

import org.springframework.http.HttpStatus;

/** A request that is well-formed JSON/HTTP but breaks a business rule or carries an unusable value. */
public class BadRequestException extends ApiException {

    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
