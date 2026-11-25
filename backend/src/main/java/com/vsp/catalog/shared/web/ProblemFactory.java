package com.vsp.catalog.shared.web;

import com.vsp.catalog.shared.domain.ErrorCode;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Builds RFC 9457 problem bodies; shared by MVC handlers and security entry points. */
public final class ProblemFactory {

    public static final String TYPE_BASE = "https://catalog.vsp.local/problems/";

    private ProblemFactory() {}

    public static Map<String, Object> problem(ErrorCode code, int status, String detail) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", TYPE_BASE + code.name().toLowerCase(Locale.ROOT).replace('_', '-'));
        m.put("title", code.title());
        m.put("status", status);
        if (detail != null) {
            m.put("detail", detail);
        }
        m.put("code", code.name());
        return m;
    }

    public static Map<String, Object> from(CatalogException e) {
        Map<String, Object> m = problem(e.code(), e.status(), e.getMessage());
        if (!e.fieldErrors().isEmpty()) {
            m.put("errors", e.fieldErrors());
        }
        m.putAll(e.properties());
        return m;
    }

    /** Minimal JSON for filters that run before the MVC message converters. */
    public static String toJson(ErrorCode code, int status, String detail) {
        return "{\"type\":\"" + TYPE_BASE + code.name().toLowerCase(Locale.ROOT).replace('_', '-')
                + "\",\"title\":\"" + code.title() + "\",\"status\":" + status + ",\"code\":\"" + code.name()
                + "\"" + (detail == null ? "" : ",\"detail\":\"" + detail.replace("\"", "'") + "\"") + "}";
    }
}
