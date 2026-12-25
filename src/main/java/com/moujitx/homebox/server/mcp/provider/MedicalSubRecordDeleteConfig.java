package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.entity.VisitExamination;
import com.moujitx.homebox.server.entity.VisitLabTest;
import com.moujitx.homebox.server.entity.VisitPrescription;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.McpDeleteHandler;
import com.moujitx.homebox.server.mcp.McpDeletePreview;
import com.moujitx.homebox.server.repository.VisitExaminationRepository;
import com.moujitx.homebox.server.repository.VisitLabTestRepository;
import com.moujitx.homebox.server.repository.VisitPrescriptionRepository;
import com.moujitx.homebox.server.service.VisitExaminationService;
import com.moujitx.homebox.server.service.VisitLabTestService;
import com.moujitx.homebox.server.service.VisitPrescriptionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
public class MedicalSubRecordDeleteConfig {

    @Bean
    public McpDeleteHandler visitExaminationMcpDeleteHandler(
            VisitExaminationRepository repository,
            VisitExaminationService service
    ) {
        return new McpDeleteHandler() {
            @Override
            public String module() {
                return "visit_examination";
            }

            @Override
            public String requiredDeleteScope() {
                return McpScope.MEDICAL_DELETE.getCode();
            }

            @Override
            public McpDeletePreview preview(Long id) {
                VisitExamination exam = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit examination not found: " + id));
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("id", exam.getId());
                details.put("name", exam.getName());
                details.put("examDate", exam.getExamDate());
                return McpDeletePreview.allowed(exam.getName() != null ? exam.getName() : "Examination #" + id, details, List.of());
            }

            @Override
            public Object captureSnapshot(Long id) {
                VisitExamination exam = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit examination not found: " + id));
                Map<String, Object> snap = new LinkedHashMap<>();
                snap.put("id", exam.getId());
                snap.put("name", exam.getName());
                snap.put("examDate", exam.getExamDate());
                snap.put("description", exam.getDescription());
                return snap;
            }

            @Override
            public void executeDelete(Long id) {
                service.delete(id);
            }
        };
    }

    @Bean
    public McpDeleteHandler visitLabTestMcpDeleteHandler(
            VisitLabTestRepository repository,
            VisitLabTestService service
    ) {
        return new McpDeleteHandler() {
            @Override
            public String module() {
                return "visit_lab_test";
            }

            @Override
            public String requiredDeleteScope() {
                return McpScope.MEDICAL_DELETE.getCode();
            }

            @Override
            public McpDeletePreview preview(Long id) {
                VisitLabTest test = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit lab test not found: " + id));
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("id", test.getId());
                details.put("name", test.getName());
                details.put("testDate", test.getTestDate());
                return McpDeletePreview.allowed(test.getName() != null ? test.getName() : "Lab test #" + id, details, List.of());
            }

            @Override
            public Object captureSnapshot(Long id) {
                VisitLabTest test = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit lab test not found: " + id));
                Map<String, Object> snap = new LinkedHashMap<>();
                snap.put("id", test.getId());
                snap.put("name", test.getName());
                snap.put("testDate", test.getTestDate());
                snap.put("description", test.getDescription());
                return snap;
            }

            @Override
            public void executeDelete(Long id) {
                service.delete(id);
            }
        };
    }

    @Bean
    public McpDeleteHandler visitPrescriptionMcpDeleteHandler(
            VisitPrescriptionRepository repository,
            VisitPrescriptionService service
    ) {
        return new McpDeleteHandler() {
            @Override
            public String module() {
                return "visit_prescription";
            }

            @Override
            public String requiredDeleteScope() {
                return McpScope.MEDICAL_DELETE.getCode();
            }

            @Override
            public McpDeletePreview preview(Long id) {
                VisitPrescription rx = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit prescription not found: " + id));
                Map<String, Object> details = new LinkedHashMap<>();
                details.put("id", rx.getId());
                details.put("prescriptionDate", rx.getPrescriptionDate());
                details.put("description", rx.getDescription());
                return McpDeletePreview.allowed("Prescription #" + id, details, List.of());
            }

            @Override
            public Object captureSnapshot(Long id) {
                VisitPrescription rx = repository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit prescription not found: " + id));
                Map<String, Object> snap = new LinkedHashMap<>();
                snap.put("id", rx.getId());
                snap.put("prescriptionDate", rx.getPrescriptionDate());
                snap.put("description", rx.getDescription());
                return snap;
            }

            @Override
            public void executeDelete(Long id) {
                service.delete(id);
            }
        };
    }
}
