package com.vsp.catalog.shared.spi;

import com.vsp.catalog.shared.csv.CsvRow;
import java.util.List;

/**
 * Applies one CSV import target (e.g. HOLIDAY). Called inside the import transaction: either every row applies or
 * the whole import is rolled back. Implementations upsert by business key.
 */
public interface ImportHandler {

    /** Target name used in {@code POST /api/v1/admin/imports/{target}}, e.g. {@code HOLIDAY}. */
    String target();

    /** Permission (besides {@code catalog.import.execute}) needed to import this target, e.g. calendar.manage. */
    String requiredPermission();

    /** Required header columns (others are optional). */
    List<String> requiredColumns();

    /** All columns understood, in documentation order. */
    List<String> columns();

    /**
     * Validates every row first, applies only when there are no errors.
     *
     * @return per-row errors (empty = applied)
     */
    ImportOutcome apply(List<CsvRow> rows);

    record RowError(int line, String column, String message) {}

    record ImportOutcome(int applied, List<RowError> errors) {

        public static ImportOutcome failed(List<RowError> errors) {
            return new ImportOutcome(0, errors);
        }
    }
}
