package com.vsp.catalog.clock.adapter.in.web;

import com.vsp.catalog.clock.adapter.out.persistence.SystemClockChangeEntity;
import com.vsp.catalog.clock.application.SystemClockService;
import com.vsp.catalog.clock.domain.ClockState;
import com.vsp.catalog.shared.audit.CatalogAuditorAware;
import com.vsp.catalog.shared.time.ClockMode;
import com.vsp.catalog.shared.web.CatalogException;
import com.vsp.catalog.shared.web.PageResponse;
import com.vsp.catalog.shared.web.Paging;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SystemClockController {

    private final SystemClockService service;

    SystemClockController(SystemClockService service) {
        this.service = service;
    }

    record ClockOverrideRequest(
            String mode,
            Instant fixedInstant,
            String offset,
            @Size(max = 300) String note) {}

    record ResetRequest(@Size(max = 300) String note) {}

    record ChangeView(
            Long id,
            ClockMode mode,
            Instant fixedInstant,
            String offset,
            String changedBy,
            Instant changedAt,
            String note) {
        static ChangeView of(SystemClockChangeEntity e) {
            return new ChangeView(
                    e.getId(),
                    e.getMode(),
                    e.getFixedInstant(),
                    e.getOffset(),
                    e.getChangedBy(),
                    e.getChangedAt(),
                    e.getNote());
        }
    }

    /** Current time as every VSP service should see it. */
    @GetMapping("/api/v1/system-clock")
    ClockState get() {
        return service.state();
    }

    @PutMapping("/api/v1/admin/system-clock")
    ClockState override(@Valid @RequestBody ClockOverrideRequest body) {
        ClockMode mode;
        try {
            mode = body.mode() == null ? null : ClockMode.valueOf(body.mode().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            mode = null;
        }
        if (mode == null || mode == ClockMode.SYSTEM) {
            throw CatalogException.field("mode", "must be FIXED or OFFSET (DELETE resets to SYSTEM)");
        }
        return service.override(
                mode, body.fixedInstant(), body.offset(), body.note(), CatalogAuditorAware.currentUser());
    }

    @DeleteMapping("/api/v1/admin/system-clock")
    ClockState reset(@RequestBody(required = false) @Valid ResetRequest body) {
        return service.reset(body == null ? null : body.note(), CatalogAuditorAware.currentUser());
    }

    @GetMapping("/api/v1/admin/system-clock/history")
    PageResponse<ChangeView> history(
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(service.history(Paging.of(page, size, Sort.unsorted())), ChangeView::of);
    }
}
