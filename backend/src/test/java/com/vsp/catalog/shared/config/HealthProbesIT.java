package com.vsp.catalog.shared.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vsp.catalog.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/** Dockerfile HEALTHCHECK and compose --wait rely on /actuator/health/readiness (public, no token). */
class HealthProbesIT extends IntegrationTestBase {

    @Test
    void exposesReadinessAndLivenessProbesWithoutAToken() throws Exception {
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
    }
}
