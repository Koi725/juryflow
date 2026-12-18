package pt.ua.juryflow.client.common.model;

import java.util.List;

/** One page of a paged list. */
public record PageResponse<T>(
        List<T> items, int page, int size, long totalElements, int totalPages) {
}
