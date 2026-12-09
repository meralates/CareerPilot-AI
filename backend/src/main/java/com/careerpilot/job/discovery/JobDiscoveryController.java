package com.careerpilot.job.discovery;

import com.careerpilot.job.WorkMode;
import com.careerpilot.job.discovery.JobDiscoveryProvider.DiscoveredJob;
import com.careerpilot.job.dto.JobPostingResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/discovery")
public class JobDiscoveryController {

    private final JobDiscoveryService service;

    public JobDiscoveryController(JobDiscoveryService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public JobDiscoveryService.Status status() {
        return service.status();
    }

    @GetMapping("/search")
    public List<JobDiscoveryService.Result> search(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location, @RequestParam(required = false) WorkMode workMode) {
        return service.search(keyword, location, workMode);
    }

    @PostMapping("/save")
    public ResponseEntity<JobPostingResponse> save(@RequestBody DiscoveredJob job) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(job));
    }
}
