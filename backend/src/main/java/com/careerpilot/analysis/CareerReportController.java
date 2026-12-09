package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.CareerReportResponse;
import com.careerpilot.analysis.dto.CareerReportResponse.Summary;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class CareerReportController {

    private final CareerReportService service;

    public CareerReportController(CareerReportService service) {
        this.service = service;
    }

    /** Yalnızca kullanıcı bu uç noktayı çağırınca AI çalışır (sayfa açılışlarında değil). */
    @PostMapping
    public CareerReportResponse generate(@RequestParam(defaultValue = "false") boolean force) {
        return service.generate(force);
    }

    @GetMapping
    public List<Summary> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public CareerReportResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
