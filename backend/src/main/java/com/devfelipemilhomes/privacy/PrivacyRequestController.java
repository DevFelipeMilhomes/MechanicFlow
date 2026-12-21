package com.devfelipemilhomes.privacy;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/privacy-requests")
public class PrivacyRequestController {
    private final PrivacyRequestService service;

    public PrivacyRequestController(PrivacyRequestService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<Void> create(@RequestBody @Valid PrivacyRequestDTO request) {
        long id = service.create(request);
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(id).toUri()).build();
    }

    @GetMapping("/pending")
    public List<PrivacyRequestResponse> pending() { return service.pending(); }

    @GetMapping("/{id}")
    public PrivacyRequestResponse get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/{id}/decision")
    public ResponseEntity<Void> decide(@PathVariable long id, @RequestBody @Valid PrivacyDecisionDTO decision) {
        service.decide(id, decision);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/execute-erasure")
    public ResponseEntity<Void> executeErasure(@PathVariable long id) {
        service.executeErasure(id);
        return ResponseEntity.noContent().build();
    }
}
