package com.oopfp.football.service.export;

import java.util.List;
import java.util.Objects;

/**
 * A plain table (title, headers, text cells). {@link Tables} turns results into Tables and an exporter writes
 * Tables, so a new result type and a new file format never touch each other.
 */
public record Table(String title, List<String> headers, List<List<String>> rows) {

    public Table {
        Objects.requireNonNull(title, "title");
        headers = List.copyOf(headers);
        rows = rows.stream().map(List::copyOf).toList();
        for (List<String> r : rows) {
            if (r.size() != headers.size()) {
                throw new IllegalArgumentException("row has " + r.size() + " cells, header has " + headers.size());
            }
        }
    }
}
