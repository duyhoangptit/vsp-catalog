package com.vsp.catalog.clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class SystemClockIT extends IntegrationTestBase {

    @Autowired
    RedissonClient redisson;

    @AfterEach
    void resetClock() throws Exception {
        mvc.perform(delete("/api/v1/admin/system-clock").with(admin()));
    }

    private String redisKey() {
        return (String)
                redisson.getBucket("vsp:clock:override", StringCodec.INSTANCE).get();
    }

    @Test
    void fixedOverrideDrivesBusinessDatesAndIsBroadcast() throws Exception {
        // 2027-12-31T17:00Z = 2028-01-01 00:00 in Asia/Ho_Chi_Minh (New Year's Day, Saturday)
        mvc.perform(
                        put("/api/v1/admin/system-clock")
                                .with(admin())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"mode\":\"FIXED\",\"fixed_instant\":\"2027-12-31T17:00:00Z\",\"note\":\"EOY test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("FIXED"))
                .andExpect(jsonPath("$.now").value("2027-12-31T17:00:00Z"))
                .andExpect(jsonPath("$.changed_by").value("admin"));

        mvc.perform(get("/api/v1/calendars/VN_BANKING_DEFAULT/today").with(reader()))
                .andExpect(jsonPath("$.date").value("2028-01-01"))
                .andExpect(jsonPath("$.kind").value("HOLIDAY"));
        mvc.perform(get("/api/v1/calendars/VN_BANKING_DEFAULT/next-working-day").with(reader()))
                .andExpect(jsonPath("$.date").value("2028-01-04")); // Mon 3/1 is the compensation day

        assertThat(redisKey()).contains("\"mode\":\"FIXED\"").contains("\"fixed_instant\":\"2027-12-31T17:00:00Z\"");

        mvc.perform(delete("/api/v1/admin/system-clock").with(admin()))
                .andExpect(jsonPath("$.mode").value("SYSTEM"));
        assertThat(redisKey()).isNull();
        mvc.perform(get("/api/v1/admin/system-clock/history").with(admin()))
                .andExpect(jsonPath("$.items[0].mode").value("SYSTEM"))
                .andExpect(jsonPath("$.items[1].note").value("EOY test"));
    }

    @Test
    void offsetModeAndValidation() throws Exception {
        mvc.perform(put("/api/v1/admin/system-clock")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"OFFSET\",\"offset\":\"P30D\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offset").value("PT720H"));
        mvc.perform(put("/api/v1/admin/system-clock")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"OFFSET\",\"offset\":\"30 days\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("offset"));
        mvc.perform(put("/api/v1/admin/system-clock")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"FIXED\",\"fixed_instant\":\"2200-01-01T00:00:00Z\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void onlyAdminsChangeTheClockButEveryoneCanReadIt() throws Exception {
        mvc.perform(get("/api/v1/system-clock").with(reader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.override_enabled").value(true));
        mvc.perform(put("/api/v1/admin/system-clock")
                        .with(reader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"OFFSET\",\"offset\":\"P1D\"}"))
                .andExpect(status().isForbidden());
    }
}
