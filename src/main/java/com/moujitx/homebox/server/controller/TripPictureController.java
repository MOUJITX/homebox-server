package com.moujitx.homebox.server.controller;

import com.moujitx.homebox.server.dto.request.SyncFileIdsRequest;
import com.moujitx.homebox.server.dto.response.TripPictureResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.service.FileService;
import com.moujitx.homebox.server.service.TripPictureService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/trips/{tripId}/pictures")
@RequiredArgsConstructor
public class TripPictureController {

    private final TripPictureService pictureService;
    private final FileService fileService;

    @GetMapping
    public ResponseEntity<List<TripPictureResponse>> getPictures(@PathVariable Long tripId) {
        return ResponseEntity.ok(pictureService.getByTripId(tripId));
    }

    @PutMapping
    public ResponseEntity<List<TripPictureResponse>> syncPictures(
            @PathVariable Long tripId,
            @RequestBody SyncFileIdsRequest body) {
        return ResponseEntity.ok(pictureService.sync(tripId, body.getFileIds()));
    }

    @PostMapping
    public ResponseEntity<TripPictureResponse> uploadPicture(
            @PathVariable Long tripId,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "fileId", required = false) Long fileId) {
        if (fileId != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(pictureService.link(tripId, fileId));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(pictureService.upload(tripId, file));
    }

    @GetMapping("/{pictureId}/file")
    public ResponseEntity<byte[]> getFile(@PathVariable Long tripId, @PathVariable Long pictureId) {
        FileRecord file = pictureService.getPictureFile(tripId, pictureId);
        byte[] data = fileService.loadFileContent(file);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.getContentType()));
        headers.setContentLength(data.length);

        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    @DeleteMapping("/{pictureId}")
    public ResponseEntity<Void> deletePicture(@PathVariable Long tripId, @PathVariable Long pictureId) {
        pictureService.delete(tripId, pictureId);
        return ResponseEntity.noContent().build();
    }
}
