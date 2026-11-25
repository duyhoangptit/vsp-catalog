package com.vsp.catalog.setting.domain;

import java.math.BigDecimal;
import java.util.Locale;
import tools.jackson.databind.json.JsonMapper;

public enum ValueType {
    STRING,
    NUMBER,
    BOOLEAN,
    JSON;

    /** @return null when valid, else the reason */
    public String validate(String value, JsonMapper json) {
        if (value == null) {
            return "is required";
        }
        return switch (this) {
            case STRING -> null;
            case NUMBER -> {
                try {
                    new BigDecimal(value.trim());
                    yield null;
                } catch (NumberFormatException e) {
                    yield "must be a number";
                }
            }
            case BOOLEAN -> {
                String v = value.trim().toLowerCase(Locale.ROOT);
                yield v.equals("true") || v.equals("false") ? null : "must be true or false";
            }
            case JSON -> {
                try {
                    json.readTree(value);
                    yield null;
                } catch (RuntimeException e) {
                    yield "must be valid JSON";
                }
            }
        };
    }
}
