package com.vsp.catalog.importer.adapter.in.web;

import com.vsp.catalog.importer.adapter.out.persistence.ImportJobEntity;
import com.vsp.catalog.importer.application.ImportService;
import com.vsp.catalog.importer.application.ImportService.TargetInfo;
import com.vsp.catalog.shared.spi.ImportHandler.RowError;
import com.vsp.catalog.shared.storage.ObjectStorage;
import com.vsp.catalog.shared.web.PageResponse;
import com.vsp.catalog.shared.web.Paging;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/admin/imports")
class ImportController {

    private static final TypeReference<List<RowError>> ERRORS = new TypeReference<>() {};

    private final ImportService imports;
    private final JsonMapper json;

    ImportController(ImportService imports, JsonMapper json) {
        this.imports = imports;
        this.json = json;
    }

    record JobView(
            Long id,
            String target,
            String status,
            String fileName,
            int totalRows,
            int appliedRows,
            int errorCount,
            List<RowError> errors,
            Instant createdAt,
            String createdBy,
            Instant finishedAt) {}

    @GetMapping("/targets")
    List<TargetInfo> targets() {
        return imports.targets();
    }

    /** Synchronous: returns the finished job (status SUCCEEDED or FAILED with row errors). */
    @PostMapping(value = "/{target}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    JobView upload(@PathVariable String target, @RequestPart("file") MultipartFile file) throws IOException {
        return view(imports.run(target, file.getOriginalFilename(), file.getBytes()));
    }

    @GetMapping
    PageResponse<JobView> list(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(imports.list(Paging.of(page, size, Sort.unsorted())), this::view);
    }

    @GetMapping("/{id}")
    JobView get(@PathVariable long id) {
        return view(imports.get(id));
    }

    @GetMapping("/{id}/file")
    ResponseEntity<InputStreamResource> file(@PathVariable long id) {
        ImportJobEntity job = imports.get(id);
        ObjectStorage.StoredObject obj = imports.file(id);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(job.getFileName())
                                .build()
                                .toString())
                .contentType(MediaType.parseMediaType("text/csv"))
                .contentLength(obj.size())
                .body(new InputStreamResource(obj.content()));
    }

    private JobView view(ImportJobEntity j) {
        return new JobView(
                j.getId(),
                j.getTarget(),
                j.getStatus(),
                j.getFileName(),
                j.getTotalRows(),
                j.getAppliedRows(),
                j.getErrorCount(),
                json.readValue(j.getErrors(), ERRORS),
                j.getCreatedAt(),
                j.getCreatedBy(),
                j.getFinishedAt());
    }
}
