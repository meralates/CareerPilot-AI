package com.careerpilot.calendar;

import com.careerpilot.calendar.dto.CalendarEntry;
import com.careerpilot.calendar.dto.CalendarEventRequest;
import com.careerpilot.calendar.dto.CalendarEventResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/calendar")
public class CalendarController {

    private final CalendarService calendarService;

    public CalendarController(CalendarService calendarService) {
        this.calendarService = calendarService;
    }

    @GetMapping
    public List<CalendarEntry> entries(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Set<CalendarEventType> types) {
        return calendarService.getEntries(from, to, types == null ? EnumSet.noneOf(CalendarEventType.class) : types);
    }

    @GetMapping("/upcoming")
    public List<CalendarEntry> upcoming(@RequestParam(defaultValue = "10") int limit) {
        return calendarService.getUpcoming(Math.max(1, Math.min(limit, 50)));
    }

    @GetMapping("/events/{id}")
    public CalendarEventResponse get(@PathVariable Long id) {
        return calendarService.getManual(id);
    }

    @PostMapping("/events")
    public ResponseEntity<CalendarEventResponse> create(@Valid @RequestBody CalendarEventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(calendarService.create(request));
    }

    @PutMapping("/events/{id}")
    public CalendarEventResponse update(@PathVariable Long id, @Valid @RequestBody CalendarEventRequest request) {
        return calendarService.update(id, request);
    }

    @DeleteMapping("/events/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        calendarService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
