package pt.ua.juryflow.edition.dto;

import java.util.List;

/** Which of the requested students were newly enrolled and which already were. */
public record EnrolmentResult(List<Long> enrolled, List<Long> alreadyEnrolled) {
}
