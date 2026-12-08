package com.careerpilot.network;

import com.careerpilot.network.dto.ReferralRequest;
import com.careerpilot.network.dto.ReferralResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contacts/{contactId}/referrals")
public class ReferralController {

    private final ReferralService referralService;

    public ReferralController(ReferralService referralService) {
        this.referralService = referralService;
    }

    @GetMapping
    public List<ReferralResponse> list(@PathVariable Long contactId) {
        return referralService.list(contactId);
    }

    @PostMapping
    public ResponseEntity<ReferralResponse> create(
            @PathVariable Long contactId, @Valid @RequestBody ReferralRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(referralService.create(contactId, request));
    }

    @PutMapping("/{id}")
    public ReferralResponse update(
            @PathVariable Long contactId, @PathVariable Long id, @Valid @RequestBody ReferralRequest request) {
        return referralService.update(contactId, id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long contactId, @PathVariable Long id) {
        referralService.delete(contactId, id);
        return ResponseEntity.noContent().build();
    }
}
