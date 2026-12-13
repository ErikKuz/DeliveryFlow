package com.deliveryflow.delivery.pagination;

import org.springframework.data.domain.PageRequest;

import com.deliveryflow.delivery.Exception.InvalidPageException;

public final class Pagination {
    private Pagination() {}

    public static int parse(String value, int defaultValue) {
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw new InvalidPageException();
        }
    }

    public static PageRequest of(int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new InvalidPageException();
        }
        return PageRequest.of(page, size);
    }
}
