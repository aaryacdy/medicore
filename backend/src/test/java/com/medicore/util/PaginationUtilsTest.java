package com.medicore.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Verifies that untrusted paging/sorting input is made safe. */
class PaginationUtilsTest {

    private static final Set<String> ALLOWED = Set.of("lastName", "createdAt");
    private static final Sort DEFAULT = Sort.by("lastName");

    @Test
    @DisplayName("page size above the maximum is clamped to 100")
    void clampsPageSize() {
        Pageable pageable = PaginationUtils.toPageable(0, 5000, null, ALLOWED, DEFAULT);
        assertThat(pageable.getPageSize()).isEqualTo(PaginationUtils.MAX_PAGE_SIZE);
    }

    @Test
    @DisplayName("negative page number becomes page 0 and size 0 becomes 1")
    void fixesNegativePageAndZeroSize() {
        Pageable pageable = PaginationUtils.toPageable(-3, 0, null, ALLOWED, DEFAULT);
        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(1);
    }

    @Test
    @DisplayName("allowed sort field with desc direction is applied")
    void appliesAllowedSort() {
        Pageable pageable = PaginationUtils.toPageable(0, 10, "createdAt,desc", ALLOWED, DEFAULT);
        assertThat(pageable.getSort().getOrderFor("createdAt")).isNotNull();
        assertThat(pageable.getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    @DisplayName("unknown sort field falls back to the default sort (prevents property injection)")
    void rejectsUnknownSortField() {
        Pageable pageable = PaginationUtils.toPageable(0, 10, "passwordHash,asc", ALLOWED, DEFAULT);
        assertThat(pageable.getSort()).isEqualTo(DEFAULT);
    }
}
