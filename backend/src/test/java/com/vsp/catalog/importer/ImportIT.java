package com.vsp.catalog.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ImportIT extends IntegrationTestBase {

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "data.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void holidayImportAppliesAllRows() throws Exception {
        mvc.perform(multipart("/api/v1/admin/imports/HOLIDAY")
                        .file(csv("calendar_code,holiday_date,name,holiday_type,cutoff_time\n"
                                + "VN_BANKING_DEFAULT,2036-01-01,Tết Dương lịch 2036,,\n"
                                + "VN_BANKING_DEFAULT,2036-12-31,Cuối năm,HALF_DAY,11:30\n"))
                        .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCEEDED"))
                .andExpect(jsonPath("$.applied_rows").value(2));
        mvc.perform(get("/api/v1/calendars/VN_BANKING_DEFAULT/days/2036-12-31").with(reader()))
                .andExpect(jsonPath("$.kind").value("HALF_DAY"));
    }

    @Test
    void oneBadRowRejectsTheWholeFile() throws Exception {
        mvc.perform(multipart("/api/v1/admin/imports/HOLIDAY")
                        .file(csv("calendar_code,holiday_date,name\n"
                                + "VN_BANKING_DEFAULT,2037-01-01,OK\n"
                                + "VN_BANKING_DEFAULT,not-a-date,Bad\n"
                                + "UNKNOWN_CAL,2037-01-02,Bad\n"))
                        .with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.error_count").value(2))
                .andExpect(jsonPath("$.errors[0].line").value(3));
        Integer count = jdbc.queryForObject(
                "select count(*) from holiday where holiday_date = date '2037-01-01'", Integer.class);
        assertThat(count).isZero();
    }

    @Test
    void lookupValuesWithParents() throws Exception {
        mvc.perform(multipart("/api/v1/admin/imports/LOOKUP_VALUE")
                        .file(
                                csv(
                                        "type_code,code,label_vi,sort_order,attributes\nGENDER,UNKNOWN,Không rõ,9,\"{\"\"hidden\"\":true}\"\n"))
                        .with(admin()))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
        mvc.perform(get("/api/v1/catalog/items?types=GENDER").with(reader()))
                .andExpect(jsonPath("$.types.GENDER.count").value(4));
    }

    @Test
    void unknownTargetIs404() throws Exception {
        mvc.perform(multipart("/api/v1/admin/imports/NOPE").file(csv("a\n1\n")).with(admin()))
                .andExpect(status().isNotFound());
    }
}
