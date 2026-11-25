package com.vsp.catalog.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.boot.logging.LoggingInitializationContext;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

/**
 * logback-spring.xml (devops/standards): profile container -> logstash JSON with a {@code level} field for Alloy ->
 * Loki; without container (IDE, tests) -> text. No logstash-logback-encoder.
 */
@ExtendWith(OutputCaptureExtension.class)
class LogbackConfigTest {

    private static final String PROBE = "com.vsp.catalog.Probe";

    private void initWithProfiles(String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        LoggingSystem loggingSystem = LoggingSystem.get(getClass().getClassLoader());
        loggingSystem.cleanUp();
        loggingSystem.beforeInitialize();
        loggingSystem.initialize(new LoggingInitializationContext(env), "classpath:logback-spring.xml", null);
    }

    private static String lineContaining(CapturedOutput output, String marker) {
        return output.getOut()
                .lines()
                .filter(l -> l.contains(marker))
                .findFirst()
                .orElseThrow();
    }

    @AfterEach
    void restore() {
        // back to text logging for the tests that run later in the same JVM
        initWithProfiles("test");
    }

    @Test
    void logsPlainTextWithoutProfile(CapturedOutput output) {
        initWithProfiles();
        LoggerFactory.getLogger(PROBE).info("plain-probe");

        assertThat(lineContaining(output, "plain-probe")).doesNotStartWith("{").contains("INFO");
    }

    @Test
    void logsPlainTextUnderTestProfile(CapturedOutput output) {
        initWithProfiles("test");
        LoggerFactory.getLogger(PROBE).info("test-probe");

        assertThat(lineContaining(output, "test-probe")).doesNotStartWith("{");
    }

    @Test
    void logsLogstashJsonUnderContainerProfile(CapturedOutput output) {
        initWithProfiles("container");
        LoggerFactory.getLogger(PROBE).info("json-probe");

        assertThat(lineContaining(output, "json-probe"))
                .startsWith("{")
                .contains("\"level\":\"INFO\"")
                .contains("\"logger_name\":\"" + PROBE + "\"")
                .contains("\"message\":\"json-probe\"")
                .contains("\"@timestamp\"");
    }

    @Test
    void logsJsonWhenLocalProfileRunsInContainer(CapturedOutput output) {
        initWithProfiles("local", "container");
        LoggerFactory.getLogger(PROBE).info("container-probe");

        assertThat(lineContaining(output, "container-probe")).startsWith("{").contains("\"level\":\"INFO\"");
    }

    @Test
    void hidesInfoFromNoisyLibraries(CapturedOutput output) {
        initWithProfiles("container");
        LoggerFactory.getLogger("org.apache.kafka.clients.Probe").info("kafka-info-probe");
        LoggerFactory.getLogger("org.redisson.Probe").info("redisson-info-probe");
        LoggerFactory.getLogger("software.amazon.awssdk.Probe").info("aws-info-probe");
        LoggerFactory.getLogger("org.apache.kafka.clients.Probe").warn("kafka-warn-probe");

        assertThat(output.getOut())
                .doesNotContain("kafka-info-probe")
                .doesNotContain("redisson-info-probe")
                .doesNotContain("aws-info-probe")
                .contains("kafka-warn-probe");
    }
}
