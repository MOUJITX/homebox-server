package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.TripAttachmentResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.TripAttachment;
import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.FileRecordRepository;
import com.moujitx.homebox.server.repository.TripAttachmentRepository;
import com.moujitx.homebox.server.repository.TripRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class TripAttachmentService {

    private final TripAttachmentRepository attachmentRepository;
    private final TripRecordRepository tripRepository;
    private final FileRecordRepository fileRecordRepository;
    private final FileService fileService;

    @Transactional(readOnly = true)
    public List<TripAttachmentResponse> getByTripId(Long tripId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Trip record not found with id: " + tripId);
        }
        return attachmentRepository.findByTripId(tripId).stream()
                .map(TripAttachmentResponse::from)
                .toList();
    }

    @Transactional
    public List<TripAttachmentResponse> sync(Long tripId, List<Long> fileIds) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));

        Set<Long> desired = fileIds != null ? new LinkedHashSet<>(fileIds) : Set.of();
        List<TripAttachment> existing = attachmentRepository.findByTripId(tripId);
        for (TripAttachment a : existing) {
            if (!desired.contains(a.getFile().getId())) {
                attachmentRepository.delete(a);
            }
        }
        for (Long fileId : desired) {
            if (!attachmentRepository.existsByTripIdAndFileId(tripId, fileId)) {
                FileRecord file = fileRecordRepository.findById(fileId)
                        .orElseThrow(() -> new ResourceNotFoundException("File not found with id: " + fileId));
                TripAttachment a = new TripAttachment();
                a.setTrip(trip);
                a.setFile(file);
                attachmentRepository.save(a);
            }
        }
        return attachmentRepository.findByTripId(tripId).stream()
                .map(TripAttachmentResponse::from)
                .toList();
    }

    @Transactional
    public TripAttachmentResponse link(Long tripId, Long fileId) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));
        FileRecord file = fileRecordRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("File not found with id: " + fileId));
        TripAttachment attachment = new TripAttachment();
        attachment.setTrip(trip);
        attachment.setFile(file);
        return TripAttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional
    public TripAttachmentResponse upload(Long tripId, MultipartFile file) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));
        FileRecord fileRecord = fileService.upload(file);
        TripAttachment attachment = new TripAttachment();
        attachment.setTrip(trip);
        attachment.setFile(fileRecord);
        return TripAttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional(readOnly = true)
    public FileRecord getAttachmentFile(Long tripId, Long attachmentId) {
        TripAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));
        if (!attachment.getTrip().getId().equals(tripId)) {
            throw new ResourceNotFoundException("Attachment not found for trip: " + tripId);
        }
        return attachment.getFile();
    }

    @Transactional
    public void delete(Long tripId, Long attachmentId) {
        TripAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));
        if (!attachment.getTrip().getId().equals(tripId)) {
            throw new ResourceNotFoundException("Attachment not found for trip: " + tripId);
        }
        attachmentRepository.delete(attachment);
    }
}
