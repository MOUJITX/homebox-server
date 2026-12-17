package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.request.CreateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.request.UpdateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.response.TicketTemplateResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.service.FileService;
import com.moujitx.homebox.server.service.TicketTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ticket-templates")
@RequiredArgsConstructor
public class TicketTemplateController {

    private final TicketTemplateService templateService;
    private final FileService fileService;

    @GetMapping
    public ResponseEntity<List<TicketTemplateResponse>> list(@RequestParam(required = false) TripType tripType) {
        return ResponseEntity.ok(templateService.list(tripType));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketTemplateResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(templateService.getById(id));
    }

    @PostMapping
    public ResponseEntity<TicketTemplateResponse> create(@Valid @RequestBody CreateTicketTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TicketTemplateResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTicketTemplateRequest request) {
        return ResponseEntity.ok(templateService.update(id, request));
    }

    @PostMapping("/{id}/duplicate")
    public ResponseEntity<TicketTemplateResponse> duplicate(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {
        String name = body != null ? body.get("name") : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.duplicate(id, name));
    }

    @PostMapping("/{id}/default")
    public ResponseEntity<TicketTemplateResponse> setDefault(@PathVariable Long id) {
        return ResponseEntity.ok(templateService.setDefault(id));
    }

    @PostMapping("/{id}/reset")
    public ResponseEntity<TicketTemplateResponse> resetBuiltIn(@PathVariable Long id) {
        return ResponseEntity.ok(templateService.resetBuiltIn(id));
    }

    @GetMapping("/{id}/background")
    public ResponseEntity<byte[]> getBackground(@PathVariable Long id) {
        FileRecord file = templateService.getBackgroundFile(id);
        byte[] data = fileService.loadFileContent(file);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.getContentType()));
        headers.setContentLength(data.length);

        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        templateService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
