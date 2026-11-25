package com.vsp.catalog.importer.application;

import com.vsp.catalog.importer.adapter.out.persistence.ImportJobEntity;
import com.vsp.catalog.importer.adapter.out.persistence.ImportJobRepository;
import com.vsp.catalog.shared.audit.CatalogAuditorAware;
import com.vsp.catalog.shared.csv.CsvParser;
import com.vsp.catalog.shared.csv.CsvRow;
import com.vsp.catalog.shared.domain.ErrorCode;
import com.vsp.catalog.shared.spi.ImportHandler;
import com.vsp.catalog.shared.spi.ImportHandler.ImportOutcome;
import com.vsp.catalog.shared.spi.ImportHandler.RowError;
import com.vsp.catalog.shared.storage.ObjectStorage;
import com.vsp.catalog.shared.web.CatalogException;
import com.vsp.catalog.shared.web.CurrentCaller;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * 1. store the original file in object storage (audit trail), 2. record a RUNNING job, 3. parse + apply in one
 * transaction (rolled back on any row error), 4. record the outcome.
 */
@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final List<ImportHandler> handlers;
    private final ImportJobRepository jobs;
    private final ObjectStorage storage;
    private final TransactionTemplate tx;
    private final JsonMapper json;
    private final Clock clock;
    private final ImportProperties props;
    private final CurrentCaller caller;

    public ImportService(
            List<ImportHandler> handlers,
            ImportJobRepository jobs,
            ObjectStorage storage,
            PlatformTransactionManager txManager,
            JsonMapper json,
            Clock clock,
            ImportProperties props,
            CurrentCaller caller) {
        this.caller = caller;
        this.handlers = handlers;
        this.jobs = jobs;
        this.storage = storage;
        this.tx = new TransactionTemplate(txManager);
        this.json = json;
        this.clock = clock;
        this.props = props;
    }

    public record TargetInfo(
            String target, String requiredPermission, List<String> requiredColumns, List<String> columns) {}

    public List<TargetInfo> targets() {
        return handlers.stream()
                .map(h -> new TargetInfo(h.target(), h.requiredPermission(), h.requiredColumns(), h.columns()))
                .toList();
    }

    public ImportJobEntity run(String target, String fileName, byte[] content) {
        ImportHandler handler = handlers.stream()
                .filter(h -> h.target().equalsIgnoreCase(target))
                .findFirst()
                .orElseThrow(() -> CatalogException.notFound("Import target", target));
        if (!caller.has(handler.requiredPermission())) {
            throw new CatalogException(
                    ErrorCode.FORBIDDEN, "Importing " + handler.target() + " requires " + handler.requiredPermission());
        }
        if (content.length == 0) {
            throw CatalogException.field("file", "is empty");
        }
        String safeName = sanitize(fileName);
        LocalDate day = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        String key = "imports/%s/%d/%02d/%02d/%s-%s"
                .formatted(
                        handler.target(),
                        day.getYear(),
                        day.getMonthValue(),
                        day.getDayOfMonth(),
                        UUID.randomUUID(),
                        safeName);
        storage.put(key, content, "text/csv");

        String user = CatalogAuditorAware.currentUser();
        ImportJobEntity job =
                tx.execute(s -> jobs.save(new ImportJobEntity(handler.target(), safeName, key, clock.instant(), user)));

        int total = 0;
        ImportOutcome outcome;
        try {
            List<CsvRow> rows = CsvParser.parse(content, handler.requiredColumns(), props.maxRows());
            total = rows.size();
            outcome = tx.execute(s -> {
                ImportOutcome o = handler.apply(rows);
                if (!o.errors().isEmpty()) {
                    s.setRollbackOnly();
                }
                return o;
            });
        } catch (CatalogException e) {
            outcome = ImportOutcome.failed(List.of(new RowError(0, null, e.getMessage())));
        } catch (RuntimeException e) {
            log.warn("Import {} #{} failed", handler.target(), job.getId(), e);
            outcome = ImportOutcome.failed(List.of(
                    new RowError(0, null, "Unexpected error: " + e.getClass().getSimpleName())));
        }
        ImportOutcome result = outcome;
        int totalRows = total;
        List<RowError> reported =
                result.errors().stream().limit(props.maxErrorsReported()).toList();
        return tx.execute(s -> {
            ImportJobEntity j = jobs.findById(job.getId()).orElseThrow();
            j.finish(
                    result.errors().isEmpty() ? ImportJobEntity.SUCCEEDED : ImportJobEntity.FAILED,
                    totalRows,
                    result.errors().isEmpty() ? result.applied() : 0,
                    result.errors().size(),
                    json.writeValueAsString(reported),
                    clock.instant());
            return jobs.save(j);
        });
    }

    public ImportJobEntity get(long id) {
        return jobs.findById(id).orElseThrow(() -> CatalogException.notFound("Import job", id));
    }

    public Page<ImportJobEntity> list(Pageable pageable) {
        return jobs.findAllByOrderByCreatedAtDesc(pageable);
    }

    public ObjectStorage.StoredObject file(long id) {
        ImportJobEntity j = get(id);
        return storage.get(j.getObjectKey()).orElseThrow(() -> CatalogException.notFound("Import file", id));
    }

    static String sanitize(String name) {
        String base = name == null || name.isBlank() ? "upload.csv" : name;
        base = base.substring(Math.max(base.lastIndexOf('/'), base.lastIndexOf('\\')) + 1);
        base = base.replaceAll("[^A-Za-z0-9._-]", "_");
        if (base.length() > 120) {
            base = base.substring(base.length() - 120);
        }
        return base.toLowerCase(Locale.ROOT).endsWith(".csv") ? base : base + ".csv";
    }
}
