package com.vsp.catalog.shared.csv;

import com.vsp.catalog.shared.spi.ImportHandler.RowError;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/** Typed cell readers that collect errors instead of throwing (so one import reports every bad row). */
public final class CsvValues {

    private final CsvRow row;
    private final List<RowError> errors;

    public CsvValues(CsvRow row, List<RowError> errors) {
        this.row = row;
        this.errors = errors;
    }

    public String required(String column) {
        String v = row.get(column);
        if (v == null) {
            errors.add(new RowError(row.line(), column, "is required"));
        }
        return v;
    }

    public String optional(String column) {
        return row.get(column);
    }

    public LocalDate date(String column, boolean required) {
        String v = required ? required(column) : optional(column);
        if (v == null) {
            return null;
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            errors.add(new RowError(row.line(), column, "must be a date yyyy-MM-dd"));
            return null;
        }
    }

    public LocalTime time(String column) {
        String v = optional(column);
        if (v == null) {
            return null;
        }
        try {
            return LocalTime.parse(v);
        } catch (DateTimeParseException e) {
            errors.add(new RowError(row.line(), column, "must be a time HH:mm[:ss]"));
            return null;
        }
    }

    public Integer integer(String column, int defaultValue) {
        String v = optional(column);
        if (v == null) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(v);
        } catch (NumberFormatException e) {
            errors.add(new RowError(row.line(), column, "must be an integer"));
            return defaultValue;
        }
    }

    public boolean bool(String column, boolean defaultValue) {
        String v = optional(column);
        if (v == null) {
            return defaultValue;
        }
        return switch (v.toLowerCase(Locale.ROOT)) {
            case "true", "1", "yes", "y" -> true;
            case "false", "0", "no", "n" -> false;
            default -> {
                errors.add(new RowError(row.line(), column, "must be true/false"));
                yield defaultValue;
            }
        };
    }

    public void error(String column, String message) {
        errors.add(new RowError(row.line(), column, message));
    }

    public int line() {
        return row.line();
    }
}
