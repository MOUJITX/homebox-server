package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.request.SyncFileIdsRequest;
import com.moujitx.homebox.server.dto.response.TripAttachmentResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.service.FileService;
import com.moujitx.homebox.server.service.TripAttachmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{tripId}/attachments")
@RequiredArgsConstructor
public class TripAttachmentController {

    private final TripAttachmentService attachmentService;
    private final FileService fileService;

    @GetMapping
    public ResponseEntity<List<TripAttachmentResponse>> getAttachments(@PathVariable Long tripId) {
        return ResponseEntity.ok(attachmentService.getByTripId(tripId));
    }

    @PutMapping
    public ResponseEntity<List<TripAttachmentResponse>> syncAttachments(
            @PathVariable Long tripId,
            @RequestBody SyncFileIdsRequest body) {
        return ResponseEntity.ok(attachmentService.sync(tripId, body.getFileIds()));
    }

    @PostMapping
    public ResponseEntity<TripAttachmentResponse> uploadAttachment(
            @PathVariable Long tripId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "fileId", required = false) Long fileId) {
        if (fileId != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(attachmentService.link(tripId, fileId));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(attachmentService.upload(tripId, file));
    }

    @GetMapping("/{attachmentId}/file")
    public ResponseEntity<byte[]> getFile(@PathVariable Long tripId, @PathVariable Long attachmentId) {
        FileRecord file = attachmentService.getAttachmentFile(tripId, attachmentId);
        byte[] data = fileService.loadFileContent(file);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.getContentType()));
        headers.setContentLength(data.length);

        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    @DeleteMapping("/{attachmentId}")
    public ResponseEntity<Void> deleteAttachment(@PathVariable Long tripId, @PathVariable Long attachmentId) {
        attachmentService.delete(tripId, attachmentId);
        return ResponseEntity.noContent().build();
    }
}
