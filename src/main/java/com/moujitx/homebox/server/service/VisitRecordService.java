package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.request.CreateVisitRecordRequest;
import com.moujitx.homebox.server.dto.request.UpdateVisitRecordRequest;
import com.moujitx.homebox.server.dto.response.VisitRecordResponse;
import com.moujitx.homebox.server.dto.response.VisitRecordParseResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.MedicalInstitution;
import com.moujitx.homebox.server.entity.VisitRecord;
import com.moujitx.homebox.server.enums.VisitSourceType;
import com.moujitx.homebox.server.enums.VisitType;
import com.moujitx.homebox.server.exception.AiRecognitionException;
import com.moujitx.homebox.server.exception.OperationNotAllowedException;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.*;
import com.moujitx.homebox.server.util.OssUrlBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class VisitRecordService {

    public static final int MAX_PARSE_IMAGES = 5;

    private final VisitRecordRepository visitRecordRepository;
    private final MedicalInstitutionRepository institutionRepository;
    private final VisitExaminationRepository examinationRepository;
    private final VisitLabTestRepository labTestRepository;
    private final VisitPrescriptionRepository prescriptionRepository;
    private final VisitAttachmentRepository attachmentRepository;
    private final VisitInvoiceRepository invoiceRepository;
    private final VisitAttachmentService visitAttachmentService;
    private final FileService fileService;
    private final DocumentRenderService documentRenderService;
    private final AiService aiService;

    @Transactional(readOnly = true)
    public Page<VisitRecordResponse> list(int page, int size, VisitType visitType, LocalDate startDate,
                                           LocalDate endDate, Long institutionId, String patientName,
                                           String diagnosis, String keyword) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "visitDate"));
        String nameFilter = (patientName != null && !patientName.isBlank()) ? patientName : null;
        String diagnosisFilter = (diagnosis != null && !diagnosis.isBlank()) ? diagnosis : null;
        String keywordFilter = (keyword != null && !keyword.isBlank()) ? keyword : null;
        return visitRecordRepository.findWithFilters(visitType, startDate, endDate, institutionId, nameFilter, diagnosisFilter, keywordFilter, pageable)
                .map(VisitRecordResponse::from);
    }

    @Transactional(readOnly = true)
    public VisitRecordResponse getById(Long id) {
        VisitRecord record = visitRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Visit record not found with id: " + id));
        return VisitRecordResponse.from(record);
    }

    @Transactional(readOnly = true)
    public List<String> getPatientNames() {
        return visitRecordRepository.findDistinctPatientNames();
    }

    public VisitRecordParseResponse parseText(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("病历文本不能为空");
        }
        try {
            return aiService.extractVisitRecordInfo(text);
        } catch (AiRecognitionException e) {
            VisitRecordParseResponse fallback = new VisitRecordParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        }
    }

    @Transactional
    public VisitRecordParseResponse parseImages(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("请至少上传一张病历图片");
        }
        if (files.size() > MAX_PARSE_IMAGES) {
            throw new IllegalArgumentException("单次最多支持上传 " + MAX_PARSE_IMAGES + " 张病历图片");
        }
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("上传的图片文件不能为空");
            }
            if (!documentRenderService.isSupportedImage(file.getOriginalFilename(), file.getContentType())) {
                throw new IllegalArgumentException("不支持的文件格式：" + file.getOriginalFilename() + "（仅支持常见图片格式）");
            }
        }

        List<VisitRecordParseResponse.UploadedFileInfo> uploadedFiles = new ArrayList<>(files.size());
        List<String> imageDataUris = new ArrayList<>(files.size());
        String prepareError = null;

        for (MultipartFile file : files) {
            FileRecord record = fileService.upload(file);
            uploadedFiles.add(new VisitRecordParseResponse.UploadedFileInfo(
                    record.getId(),
                    record.getOriginalFilename(),
                    OssUrlBuilder.build(record.getStoredFilename(), record.getOriginalFilename()),
                    record.getContentType()));
            if (prepareError == null) {
                try {
                    byte[] bytes = fileService.loadFileContent(record);
                    imageDataUris.add(documentRenderService.prepareImageForAi(
                            bytes, record.getContentType(), record.getOriginalFilename()));
                } catch (Exception e) {
                    log.warn("Failed to prepare visit image {} for AI", record.getOriginalFilename(), e);
                    prepareError = "图片解析失败（" + record.getOriginalFilename() + "）：" + e.getMessage();
                }
            }
        }

        if (prepareError != null) {
            VisitRecordParseResponse fallback = new VisitRecordParseResponse();
            fallback.setUploadedFiles(uploadedFiles);
            fallback.setParseError(prepareError);
            return fallback;
        }

        try {
            VisitRecordParseResponse result = aiService.extractVisitRecordInfoFromImages(imageDataUris);
            result.setUploadedFiles(uploadedFiles);
            return result;
        } catch (AiRecognitionException e) {
            log.warn("AI visit image extraction failed: {}", e.getMessage());
            VisitRecordParseResponse fallback = new VisitRecordParseResponse();
            fallback.setUploadedFiles(uploadedFiles);
            fallback.setParseError(e.getMessage());
            return fallback;
        }
    }

    @Transactional
    public VisitRecordResponse create(CreateVisitRecordRequest request) {
        MedicalInstitution institution = institutionRepository.findById(request.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Medical institution not found with id: " + request.getInstitutionId()));

        VisitRecord record = new VisitRecord();
        record.setPatientName(request.getPatientName());
        record.setPatientAge(request.getPatientAge());
        record.setPatientGender(request.getPatientGender());
        record.setVisitType(request.getVisitType());
        record.setVisitDate(request.getVisitDate());
        record.setInstitution(institution);
        record.setMedicalContent(request.getMedicalContent());
        record.setDiagnosis(request.getDiagnosis());
        record.setDoctor(request.getDoctor());
        record.setDepartment(request.getDepartment());
        record.setDischargeDate(request.getDischargeDate());
        record.setDischargeDept(request.getDischargeDept());

        VisitRecord saved = visitRecordRepository.save(record);

        if (request.getAttachmentFileIds() != null && !request.getAttachmentFileIds().isEmpty()) {
            for (Long fileId : new LinkedHashSet<>(request.getAttachmentFileIds())) {
                if (fileId != null) {
                    visitAttachmentService.link(saved.getId(), fileId, VisitSourceType.RECORD, saved.getId());
                }
            }
        }

        return VisitRecordResponse.from(saved);
    }

    @Transactional
    public VisitRecordResponse update(Long id, UpdateVisitRecordRequest request) {
        VisitRecord record = visitRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Visit record not found with id: " + id));

        if (request.getPatientName() != null) record.setPatientName(request.getPatientName());
        if (request.getPatientAge() != null) record.setPatientAge(request.getPatientAge());
        if (request.getPatientGender() != null) record.setPatientGender(request.getPatientGender());
        if (request.getVisitType() != null) record.setVisitType(request.getVisitType());
        if (request.getVisitDate() != null) record.setVisitDate(request.getVisitDate());
        if (request.getInstitutionId() != null) {
            MedicalInstitution institution = institutionRepository.findById(request.getInstitutionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Medical institution not found with id: " + request.getInstitutionId()));
            record.setInstitution(institution);
        }
        if (request.getMedicalContent() != null) record.setMedicalContent(request.getMedicalContent());
        if (request.getDiagnosis() != null) record.setDiagnosis(request.getDiagnosis());
        if (request.getDoctor() != null) record.setDoctor(request.getDoctor());
        if (request.getDepartment() != null) record.setDepartment(request.getDepartment());
        if (request.getDischargeDate() != null) record.setDischargeDate(request.getDischargeDate());
        if (request.getDischargeDept() != null) record.setDischargeDept(request.getDischargeDept());

        return VisitRecordResponse.from(visitRecordRepository.save(record));
    }

    @Transactional
    public void delete(Long id) {
        VisitRecord record = visitRecordRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Visit record not found with id: " + id));

        boolean hasSubRecords = examinationRepository.countByVisitId(id) > 0
                || labTestRepository.countByVisitId(id) > 0
                || prescriptionRepository.countByVisitId(id) > 0;

        if (hasSubRecords) {
            throw new OperationNotAllowedException("Cannot delete visit record with existing sub-records");
        }

        visitRecordRepository.delete(record);
    }
}
