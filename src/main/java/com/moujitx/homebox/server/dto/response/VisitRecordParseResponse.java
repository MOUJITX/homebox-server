package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.enums.Gender;
import com.moujitx.homebox.server.enums.VisitType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class VisitRecordParseResponse {

    private String patientName;
    private Integer patientAge;
    private Gender patientGender;
    private VisitType visitType;
    private LocalDate visitDate;
    private String medicalContent;
    private String diagnosis;
    private String doctor;
    private String department;
    private LocalDate dischargeDate;
    private String dischargeDept;
    private List<UploadedFileInfo> uploadedFiles;
    private String parseError;

    public record UploadedFileInfo(
            Long fileId,
            String originalFilename,
            String fileUrl,
            String contentType
    ) {}
}
