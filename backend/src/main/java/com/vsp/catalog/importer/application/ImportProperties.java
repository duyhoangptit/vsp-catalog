package com.vsp.catalog.importer.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("catalog.importing")
public record ImportProperties(int maxRows, int maxErrorsReported) {

    public ImportProperties {
        maxRows = maxRows <= 0 ? 50_000 : maxRows;
        maxErrorsReported = maxErrorsReported <= 0 ? 200 : maxErrorsReported;
    }
}
