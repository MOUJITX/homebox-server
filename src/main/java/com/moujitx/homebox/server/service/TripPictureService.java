package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.TripPictureResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.TripPicture;
import com.moujitx.homebox.server.entity.TripRecord;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.FileRecordRepository;
import com.moujitx.homebox.server.repository.TripPictureRepository;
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
public class TripPictureService {

    private final TripPictureRepository pictureRepository;
    private final TripRecordRepository tripRepository;
    private final FileRecordRepository fileRecordRepository;
    private final FileService fileService;

    @Transactional(readOnly = true)
    public List<TripPictureResponse> getByTripId(Long tripId) {
        if (!tripRepository.existsById(tripId)) {
            throw new ResourceNotFoundException("Trip record not found with id: " + tripId);
        }
        return pictureRepository.findByTripId(tripId).stream()
                .map(TripPictureResponse::from)
                .toList();
    }

    @Transactional
    public List<TripPictureResponse> sync(Long tripId, List<Long> fileIds) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));

        Set<Long> desired = fileIds != null ? new LinkedHashSet<>(fileIds) : Set.of();
        List<TripPicture> existing = pictureRepository.findByTripId(tripId);
        for (TripPicture p : existing) {
            if (!desired.contains(p.getFile().getId())) {
                pictureRepository.delete(p);
            }
        }
        for (Long fileId : desired) {
            if (!pictureRepository.existsByTripIdAndFileId(tripId, fileId)) {
                FileRecord file = fileRecordRepository.findById(fileId)
                        .orElseThrow(() -> new ResourceNotFoundException("File not found with id: " + fileId));
                TripPicture p = new TripPicture();
                p.setTrip(trip);
                p.setFile(file);
                pictureRepository.save(p);
            }
        }
        return pictureRepository.findByTripId(tripId).stream()
                .map(TripPictureResponse::from)
                .toList();
    }

    @Transactional
    public TripPictureResponse link(Long tripId, Long fileId) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));
        FileRecord file = fileRecordRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("File not found with id: " + fileId));
        TripPicture picture = new TripPicture();
        picture.setTrip(trip);
        picture.setFile(file);
        return TripPictureResponse.from(pictureRepository.save(picture));
    }

    @Transactional
    public TripPictureResponse upload(Long tripId, MultipartFile file) {
        TripRecord trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResourceNotFoundException("Trip record not found with id: " + tripId));
        FileRecord fileRecord = fileService.upload(file);
        TripPicture picture = new TripPicture();
        picture.setTrip(trip);
        picture.setFile(fileRecord);
        return TripPictureResponse.from(pictureRepository.save(picture));
    }

    @Transactional(readOnly = true)
    public FileRecord getPictureFile(Long tripId, Long pictureId) {
        TripPicture picture = pictureRepository.findById(pictureId)
                .orElseThrow(() -> new ResourceNotFoundException("Picture not found with id: " + pictureId));
        if (!picture.getTrip().getId().equals(tripId)) {
            throw new ResourceNotFoundException("Picture not found for trip: " + tripId);
        }
        return picture.getFile();
    }

    @Transactional
    public void delete(Long tripId, Long pictureId) {
        TripPicture picture = pictureRepository.findById(pictureId)
                .orElseThrow(() -> new ResourceNotFoundException("Picture not found with id: " + pictureId));
        if (!picture.getTrip().getId().equals(tripId)) {
            throw new ResourceNotFoundException("Picture not found for trip: " + tripId);
        }
        pictureRepository.delete(picture);
    }
}
