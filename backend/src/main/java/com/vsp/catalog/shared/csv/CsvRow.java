package com.vsp.catalog.shared.csv;

import java.util.Map;

/**
 * One data row of a CSV file; values keyed by lower-case header name, blank cells are {@code null}.
 *
 * @param line 1-based physical line number of the row in the file (header = line 1)
 */
public record CsvRow(int line, Map<String, String> values) {

    public String get(String column) {
        return values.get(column);
    }
}
