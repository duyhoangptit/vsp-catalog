package com.vsp.catalog.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.vsp.catalog.shared.csv.CsvParser;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.web.CatalogException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvParserTest {

    @Test
    void parsesQuotedFieldsBomAndBlankCells() {
        String csv = "﻿Code,Name,Note\r\nA,\"Tết, \"\"mùng 1\"\"\",\n\nB,\"multi\nline\",x\n";
        List<CsvRow> rows = CsvParser.parse(csv.getBytes(StandardCharsets.UTF_8), List.of("code", "name"), 10);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).get("name")).isEqualTo("Tết, \"mùng 1\"");
        assertThat(rows.get(0).get("note")).isNull();
        assertThat(rows.get(0).line()).isEqualTo(2);
        assertThat(rows.get(1).get("name")).isEqualTo("multi\nline");
        assertThat(rows.get(1).line()).isEqualTo(4);
    }

    @Test
    void rejectsMissingColumnsAndTooManyRows() {
        assertThatThrownBy(() -> CsvParser.parse("a\n1".getBytes(StandardCharsets.UTF_8), List.of("b"), 10))
                .isInstanceOf(CatalogException.class)
                .hasMessageContaining("Missing columns: b");
        assertThatThrownBy(() -> CsvParser.parse("a\n1\n2".getBytes(StandardCharsets.UTF_8), List.of("a"), 1))
                .isInstanceOf(CatalogException.class);
    }
}
