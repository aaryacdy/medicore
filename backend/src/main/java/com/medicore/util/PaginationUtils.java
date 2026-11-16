package com.medicore.util;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Builds a safe {@link Pageable} from raw request parameters.
 *
 * <ul>
 *   <li>Page size is clamped to 1..{@value #MAX_PAGE_SIZE} so nobody can request a million rows.</li>
 *   <li>Only white-listed sort fields are accepted; anything else falls back to the default.
 *       This prevents errors (and information leaks) from sorting by unknown properties.</li>
 * </ul>
 */
public final class PaginationUtils {

    public static final int MAX_PAGE_SIZE = 100;

    private PaginationUtils() {
    }

    /**
     * @param sort format "field,direction" – for example "lastName,asc" or "appointmentDate,desc"
     */
    public static Pageable toPageable(int page, int size, String sort, Set<String> allowedFields, Sort defaultSort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize, parseSort(sort, allowedFields, defaultSort));
    }

    static Sort parseSort(String sort, Set<String> allowedFields, Sort defaultSort) {
        if (sort == null || sort.isBlank()) {
            return defaultSort;
        }
        String[] parts = sort.split(",");
        String field = parts[0].trim();
        if (!allowedFields.contains(field)) {
            return defaultSort;
        }
        boolean descending = parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim());
        return descending ? Sort.by(field).descending() : Sort.by(field).ascending();
    }
}
