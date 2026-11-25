package com.vsp.catalog.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * springdoc names OpenAPI schemas by simple class name: two web DTOs with the same simple name collapse into one
 * schema and the generated frontend client (@vsp/api-catalog) gets the wrong type for one of the endpoints.
 */
class DtoNamingTest {

    @Test
    void webDtoSimpleNamesAreUnique() {
        Map<String, List<String>> bySimpleName = new ClassFileImporter()
                        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages("com.vsp.catalog")
                        .stream()
                        .filter(c -> c.isRecord() && c.getPackageName().contains(".adapter.in.web"))
                        .collect(Collectors.groupingBy(
                                JavaClass::getSimpleName,
                                Collectors.mapping(JavaClass::getFullName, Collectors.toList())));
        assertThat(bySimpleName.values().stream().filter(l -> l.size() > 1).toList())
                .isEmpty();
    }
}
