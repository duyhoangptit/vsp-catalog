package com.vsp.catalog.setting;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class SettingIT extends IntegrationTestBase {

    @Test
    void privateSettingsAreHiddenFromNonAdmins() throws Exception {
        mvc.perform(post("/api/v1/admin/settings")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"payment.max-retry\",\"value\":\"3\",\"value_type\":\"NUMBER\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/settings/payment.max-retry").with(reader())).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/settings/payment.max-retry").with(admin()))
                .andExpect(jsonPath("$.value").value("3"));
        mvc.perform(get("/api/v1/settings/ui.default-page-size").with(reader()))
                .andExpect(jsonPath("$.value").value("20"));
    }

    @Test
    void valueMustMatchType() throws Exception {
        mvc.perform(post("/api/v1/admin/settings")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"key\":\"x.flag\",\"value\":\"maybe\",\"value_type\":\"BOOLEAN\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0].field").value("value"));
    }
}
