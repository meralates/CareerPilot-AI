package com.careerpilot.network;

import com.careerpilot.network.dto.InteractionRequest;
import com.careerpilot.network.dto.InteractionResponse;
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
@RequestMapping("/api/contacts/{contactId}/interactions")
public class InteractionController {

    private final InteractionService interactionService;

    public InteractionController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping
    public List<InteractionResponse> list(@PathVariable Long contactId) {
        return interactionService.list(contactId);
    }

    @PostMapping
    public ResponseEntity<InteractionResponse> create(
            @PathVariable Long contactId, @Valid @RequestBody InteractionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(interactionService.create(contactId, request));
    }

    @PutMapping("/{id}")
    public InteractionResponse update(
            @PathVariable Long contactId, @PathVariable Long id, @Valid @RequestBody InteractionRequest request) {
        return interactionService.update(contactId, id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long contactId, @PathVariable Long id) {
        interactionService.delete(contactId, id);
        return ResponseEntity.noContent().build();
    }
}
