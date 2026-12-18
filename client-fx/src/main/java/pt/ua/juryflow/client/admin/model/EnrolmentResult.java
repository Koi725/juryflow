package pt.ua.juryflow.client.admin.model;

import java.util.List;

public record EnrolmentResult(
        List<Long> enrolled, List<Long> alreadyEnrolled) {
}
