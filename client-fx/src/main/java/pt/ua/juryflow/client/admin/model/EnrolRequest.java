package pt.ua.juryflow.client.admin.model;

import java.util.List;

public record EnrolRequest(
        List<Long> studentIds) {
}
