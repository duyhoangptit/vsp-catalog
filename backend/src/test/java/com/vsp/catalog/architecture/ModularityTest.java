package com.vsp.catalog.architecture;

import com.vsp.catalog.CatalogApplication;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    @Test
    void verifiesModuleBoundaries() {
        ApplicationModules.of(CatalogApplication.class).verify();
    }
}
