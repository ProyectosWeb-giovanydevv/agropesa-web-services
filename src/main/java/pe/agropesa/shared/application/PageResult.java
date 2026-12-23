package pe.agropesa.shared.application;

import java.util.List;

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
}
