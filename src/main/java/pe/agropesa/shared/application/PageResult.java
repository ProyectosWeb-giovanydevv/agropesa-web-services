package pe.agropesa.shared.application;

import java.util.List;
import java.util.function.Function;

/**
 * Stable paginated response for clients, independent from Spring Data.
 *
 * @param content       items of the current page
 * @param page          zero-based page number
 * @param size          requested page size
 * @param totalElements total number of items
 * @param totalPages    total number of pages
 * @param <T>           item type
 */
public record PageResult<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * @param mapper function applied to every item
     * @param <R>    new item type
     * @return a page with the same metadata and mapped items
     */
    public <R> PageResult<R> map(Function<T, R> mapper) {
        return new PageResult<>(content.stream().map(mapper).toList(), page, size, totalElements, totalPages);
    }
}
