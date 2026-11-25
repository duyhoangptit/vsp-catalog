package com.vsp.catalog.shared.csv;

import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.web.CatalogException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Minimal RFC 4180 parser: UTF-8 (BOM tolerated), comma separated, double-quote escaping, header row required. */
public final class CsvParser {

    private CsvParser() {}

    public static List<CsvRow> parse(byte[] content, List<String> requiredColumns, int maxRows) {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        List<Record> records = records(text);
        if (records.isEmpty()) {
            throw new CatalogException(ErrorCode.IMPORT_FAILED, "File is empty");
        }
        List<String> header = records.get(0).fields().stream()
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .toList();
        List<String> missing =
                requiredColumns.stream().filter(c -> !header.contains(c)).toList();
        if (!missing.isEmpty()) {
            throw new CatalogException(ErrorCode.IMPORT_FAILED, "Missing columns: " + String.join(", ", missing));
        }
        if (records.size() - 1 > maxRows) {
            throw new CatalogException(ErrorCode.IMPORT_FAILED, "Too many rows (max " + maxRows + ")");
        }
        List<CsvRow> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            Record r = records.get(i);
            if (r.fields().stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, String> values = new HashMap<>();
            for (int c = 0; c < header.size(); c++) {
                String v = c < r.fields().size() ? r.fields().get(c).trim() : "";
                values.put(header.get(c), v.isEmpty() ? null : v);
            }
            rows.add(new CsvRow(r.line(), values));
        }
        return rows;
    }

    private record Record(int line, List<String> fields) {}

    private static List<Record> records(String text) {
        List<Record> out = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        int line = 1;
        int recordLine = 1;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    if (ch == '\n') {
                        line++;
                    }
                    field.append(ch);
                }
            } else if (ch == '"' && field.isEmpty()) {
                quoted = true;
            } else if (ch == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                fields.add(field.toString());
                field.setLength(0);
                out.add(new Record(recordLine, List.copyOf(fields)));
                fields.clear();
                line++;
                recordLine = line;
            } else {
                field.append(ch);
            }
        }
        if (quoted) {
            throw new CatalogException(ErrorCode.IMPORT_FAILED, "Unterminated quoted field near line " + recordLine);
        }
        if (!field.isEmpty() || !fields.isEmpty()) {
            fields.add(field.toString());
            out.add(new Record(recordLine, List.copyOf(fields)));
        }
        return out;
    }
}
