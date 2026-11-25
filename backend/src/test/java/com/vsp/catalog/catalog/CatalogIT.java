package com.vsp.catalog.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class CatalogIT extends IntegrationTestBase {

    @Test
    void oneCallLoadsSeveralDropdowns() throws Exception {
        mvc.perform(get("/api/v1/catalog/items?types=GENDER,BANK,PROVINCE,CURRENCY&lang=en")
                        .with(reader()))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andExpect(jsonPath("$.types.GENDER.items[0].code").value("MALE"))
                .andExpect(jsonPath("$.types.GENDER.items[0].label").value("Male"))
                .andExpect(
                        jsonPath("$.types.BANK.items[0].attributes.napas_bin").value("970436"))
                .andExpect(jsonPath("$.types.PROVINCE.count").value(34))
                .andExpect(jsonPath("$.types.CURRENCY.items[0].code").value("VND"));
    }

    @Test
    void etagGives304UntilDataChanges() throws Exception {
        String etag = mvc.perform(get("/api/v1/catalog/items?types=ID_DOC_TYPE").with(reader()))
                .andReturn()
                .getResponse()
                .getHeader(HttpHeaders.ETAG);
        mvc.perform(get("/api/v1/catalog/items?types=ID_DOC_TYPE")
                        .with(reader())
                        .header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isNotModified());

        long typeId = jdbc.queryForObject("select id from lookup_type where code = 'ID_DOC_TYPE'", Long.class);
        mvc.perform(post("/api/v1/admin/lookup-types/" + typeId + "/values")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"DRIVER_LICENSE\",\"label_vi\":\"Giấy phép lái xe\",\"sort_order\":3,"
                                + "\"attributes\":{\"max_length\":12}}"))
                .andExpect(status().isCreated());

        String newEtag = mvc.perform(get("/api/v1/catalog/items?types=ID_DOC_TYPE")
                        .with(reader())
                        .header(HttpHeaders.IF_NONE_MATCH, etag))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.types.ID_DOC_TYPE.count").value(3))
                .andExpect(jsonPath("$.types.ID_DOC_TYPE.items[2].attributes.max_length")
                        .value(12))
                .andReturn()
                .getResponse()
                .getHeader(HttpHeaders.ETAG);
        assertThat(newEtag).isNotEqualTo(etag);
    }

    @Test
    void cascadingWardsByProvince() throws Exception {
        mvc.perform(post("/api/v1/admin/admin-units")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"code\":\"00004\",\"level\":\"WARD\",\"unit_type\":\"PHUONG\",\"parent_code\":\"01\","
                                        + "\"name_vi\":\"Phường Ba Đình\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.parent_code").value("01"));
        mvc.perform(get("/api/v1/catalog/items?types=WARD&parent_code=01").with(reader()))
                .andExpect(jsonPath("$.types.WARD.items[0].parent_type").value("PROVINCE"))
                .andExpect(jsonPath("$.types.WARD.items[0].label").value("Phường Ba Đình"));
        mvc.perform(get("/api/v1/admin-units/provinces/01/wards").with(reader()))
                .andExpect(jsonPath("$[0].code").value("00004"));
    }

    @Test
    void unknownAndReservedTypes() throws Exception {
        mvc.perform(get("/api/v1/catalog/items?types=GENDER,NOPE").with(reader()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.unknown_types[0]").value("NOPE"));
        mvc.perform(post("/api/v1/admin/lookup-types")
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"BANK\",\"name\":\"x\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("RESERVED_CODE"));
    }

    @Test
    void bankLookupsByBin() throws Exception {
        mvc.perform(get("/api/v1/banks/by-bin/970418").with(reader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("BIDV"));
    }
}
