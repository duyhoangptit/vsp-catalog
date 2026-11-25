package com.vsp.catalog.catalog;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

class SecurityIT extends IntegrationTestBase {

    @Test
    void readsNeedAToken() throws Exception {
        mvc.perform(get("/api/v1/catalog/types"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/v1/catalog/types").with(reader())).andExpect(status().isOk());
    }

    @Test
    void writesNeedACatalogPermission() throws Exception {
        mvc.perform(post("/api/v1/admin/lookup-types")
                        .with(reader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"X_TYPE\",\"name\":\"x\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void eachAreaNeedsItsOwnPermission() throws Exception {
        var editor = withPerms("editor", "catalog.lookup.manage", "catalog.import.execute");
        mvc.perform(post("/api/v1/admin/lookup-types")
                        .with(editor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"PERM_TEST\",\"name\":\"x\"}"))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/v1/admin/system-clock")
                        .with(editor)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"OFFSET\",\"offset\":\"P1D\"}"))
                .andExpect(status().isForbidden());
        // import.execute alone is not enough: HOLIDAY also needs catalog.calendar.manage
        mvc.perform(multipart("/api/v1/admin/imports/HOLIDAY")
                        .file(new MockMultipartFile(
                                "file",
                                "h.csv",
                                "text/csv",
                                "calendar_code,holiday_date,name\nVN_BANKING_DEFAULT,2038-01-01,X\n"
                                        .getBytes(StandardCharsets.UTF_8)))
                        .with(editor))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void openApiUsesTheSnakeCaseWireFormat() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.schemas.ClockState.properties.real_now")
                        .exists())
                .andExpect(jsonPath("$.components.schemas.ClockState.properties.realNow")
                        .doesNotExist());
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
