package com.vsp.catalog.calendar;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CalendarIT extends IntegrationTestBase {

    private static final String CAL = "/api/v1/calendars/VN_BANKING_DEFAULT";

    @Test
    void seededTenYearHolidaysResolve() throws Exception {
        mvc.perform(get(CAL + "/days/2027-02-08").with(reader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.working").value(false))
                .andExpect(jsonPath("$.kind").value("HOLIDAY"))
                .andExpect(jsonPath("$.name").value("Tết Nguyên đán (mùng 3)"));
        // 1/5/2027 is a Saturday -> compensated on Monday 3/5
        mvc.perform(get(CAL + "/days/2027-05-03").with(reader()))
                .andExpect(jsonPath("$.kind").value("HOLIDAY"))
                .andExpect(jsonPath("$.name").value("Nghỉ bù Quốc tế Lao động (1/5)"));
        mvc.perform(get(CAL + "/days/2035-04-17").with(reader()))
                .andExpect(jsonPath("$.name").value("Giỗ Tổ Hùng Vương (10/3 âm lịch)"));
        mvc.perform(get(CAL + "/holidays?year=2030").with(reader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].date").value("2030-01-01"));
    }

    @Test
    void nextWorkingDaySkipsTetAndCompensationDays() throws Exception {
        // Thu 2027-02-04 -> Tết 5..9, compensation 10, 11 -> Fri 12
        mvc.perform(get(CAL + "/next-working-day?from=2027-02-04").with(reader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2027-02-12"));
        mvc.perform(get(CAL + "/previous-working-day?from=2027-02-12").with(reader()))
                .andExpect(jsonPath("$.date").value("2027-02-04"));
        mvc.perform(get(CAL + "/working-days?from=2027-02-01&to=2027-02-14").with(reader()))
                .andExpect(jsonPath("$.working_days").value(5));
    }

    @Test
    void adminChangesAreVisibleImmediately() throws Exception {
        long calId =
                jdbc.queryForObject("select id from working_calendar where code = 'VN_BANKING_DEFAULT'", Long.class);
        mvc.perform(get(CAL + "/days/2031-06-10").with(reader()))
                .andExpect(jsonPath("$.kind").value("WORKING_DAY"));

        String body = mvc.perform(
                        post("/api/v1/admin/calendars/" + calId + "/holidays")
                                .with(admin())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"holiday_date\":\"2031-06-10\",\"name\":\"Nửa ngày\",\"holiday_type\":\"HALF_DAY\",\"cutoff_time\":\"12:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.updated_at").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(get(CAL + "/days/2031-06-10").with(reader()))
                .andExpect(jsonPath("$.kind").value("HALF_DAY"))
                .andExpect(jsonPath("$.cutoff_time").value("12:00:00"));

        // stale version -> 409
        mvc.perform(put("/api/v1/admin/holidays/" + id)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":99,\"holiday_date\":\"2031-06-10\",\"name\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        mvc.perform(delete("/api/v1/admin/holidays/" + id + "?version=0").with(admin()))
                .andExpect(status().isNoContent());
        mvc.perform(get(CAL + "/days/2031-06-10").with(reader()))
                .andExpect(jsonPath("$.kind").value("WORKING_DAY"));

        // soft-deleted row no longer blocks the same date (partial unique index)
        mvc.perform(post("/api/v1/admin/calendars/" + calId + "/holidays")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holiday_date\":\"2031-06-10\",\"name\":\"Lại\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void halfDayRequiresCutoff() throws Exception {
        long calId =
                jdbc.queryForObject("select id from working_calendar where code = 'VN_BANKING_DEFAULT'", Long.class);
        mvc.perform(post("/api/v1/admin/calendars/" + calId + "/holidays")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"holiday_date\":\"2031-06-11\",\"name\":\"x\",\"holiday_type\":\"HALF_DAY\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("cutoff_time"));
    }

    @Test
    void unknownCalendarIs404() throws Exception {
        mvc.perform(get("/api/v1/calendars/NOPE/today").with(reader()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
