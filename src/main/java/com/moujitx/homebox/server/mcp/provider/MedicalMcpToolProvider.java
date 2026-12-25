package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.*;
import com.moujitx.homebox.server.dto.response.VisitExaminationResponse;
import com.moujitx.homebox.server.dto.response.VisitLabTestResponse;
import com.moujitx.homebox.server.dto.response.VisitPrescriptionResponse;
import com.moujitx.homebox.server.dto.response.VisitRecordResponse;
import com.moujitx.homebox.server.entity.MedicalInstitution;
import com.moujitx.homebox.server.enums.Gender;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.VisitType;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.MedicalInstitutionRepository;
import com.moujitx.homebox.server.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.util.*;

@Component
@RequiredArgsConstructor
public class MedicalMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private static final List<String> VISIT_TYPES = Arrays.stream(VisitType.values()).map(Enum::name).toList();
    private static final List<String> GENDERS = Arrays.stream(Gender.values()).map(Enum::name).toList();

    private final VisitRecordService visitRecordService;
    private final VisitExaminationService examinationService;
    private final VisitLabTestService labTestService;
    private final VisitPrescriptionService prescriptionService;
    private final VisitAttachmentService attachmentService;
    private final VisitInvoiceService invoiceService;
    private final MedicalInstitutionRepository institutionRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_visit_records",
                        "Lists medical visit records (sensitive scope: medical:read) with optional visitType, date range, institution, patientName, diagnosis, and keyword filters.",
                        "medical",
                        "READ",
                        Set.of(McpScope.MEDICAL_READ.getCode()),
                        McpSchemaBuilder.object()
                                .stringEnum("visitType", "Visit type (OUTPATIENT or INPATIENT)", VISIT_TYPES, false)
                                .string("startDate", "Start date (YYYY-MM-DD)")
                                .string("endDate", "End date (YYYY-MM-DD)")
                                .integer("institutionId", "Medical institution ID")
                                .string("institutionName", "Medical institution name (auto-resolved)")
                                .string("patientName", "Patient name")
                                .string("diagnosis", "Diagnosis filter")
                                .string("keyword", "Keyword search")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            VisitType visitType = parseEnum(VisitType.class, McpArgs.str(args, "visitType"), "visitType");
                            LocalDate startDate = McpArgs.date(args, "startDate");
                            LocalDate endDate = McpArgs.date(args, "endDate");
                            Long institutionId = resolveInstitutionId(args, false);
                            String patientName = McpArgs.str(args, "patientName");
                            String diagnosis = McpArgs.str(args, "diagnosis");
                            String keyword = McpArgs.str(args, "keyword");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(visitRecordService.list(
                                    page, size, visitType, startDate, endDate, institutionId, patientName, diagnosis, keyword
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_visit_record_detail",
                        "Gets full details of a medical visit record, aggregating examinations, lab tests, prescriptions, linked invoices, and attachments.",
                        "medical",
                        "READ",
                        Set.of(McpScope.MEDICAL_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Visit record ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            return McpToolResult.of(buildAggregatedDetail(id), String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_visit_record",
                        "Creates a new medical visit record (sensitive scope: medical:write). Supports institutionName auto-matching.",
                        "medical",
                        "CREATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("patientName", "Patient name")
                                .integer("patientAge", "Patient age")
                                .stringEnum("patientGender", "Patient gender", GENDERS, false)
                                .stringEnum("visitType", "Visit type", VISIT_TYPES, true)
                                .stringRequired("visitDate", "Visit date (YYYY-MM-DD)")
                                .integer("institutionId", "Medical institution ID (or provide institutionName)")
                                .string("institutionName", "Medical institution name (auto-matched)")
                                .string("department", "Department")
                                .string("doctor", "Attending doctor")
                                .string("diagnosis", "Diagnosis")
                                .string("medicalContent", "Medical notes / chief complaint / treatment summary")
                                .string("dischargeDate", "Discharge date for INPATIENT (YYYY-MM-DD)")
                                .string("dischargeDept", "Discharge department for INPATIENT")
                                .build(),
                        (ctx, args) -> {
                            CreateVisitRecordRequest req = new CreateVisitRecordRequest();
                            req.setPatientName(McpArgs.strRequired(args, "patientName"));
                            req.setPatientAge(McpArgs.intVal(args, "patientAge", null));
                            req.setPatientGender(parseEnum(Gender.class, McpArgs.str(args, "patientGender"), "patientGender"));
                            req.setVisitType(parseEnum(VisitType.class, McpArgs.strRequired(args, "visitType"), "visitType"));
                            LocalDate visitDate = McpArgs.date(args, "visitDate");
                            if (visitDate == null) throw new IllegalArgumentException("visitDate is required");
                            req.setVisitDate(visitDate);
                            req.setInstitutionId(resolveInstitutionId(args, true));
                            req.setDepartment(McpArgs.str(args, "department"));
                            req.setDoctor(McpArgs.str(args, "doctor"));
                            req.setDiagnosis(McpArgs.str(args, "diagnosis"));
                            req.setMedicalContent(McpArgs.str(args, "medicalContent"));
                            req.setDischargeDate(McpArgs.date(args, "dischargeDate"));
                            req.setDischargeDept(McpArgs.str(args, "dischargeDept"));

                            VisitRecordResponse created = visitRecordService.create(req);
                            return McpToolResult.of(created, String.valueOf(created.id()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_visit_record",
                        "Updates an existing medical visit record by ID.",
                        "medical",
                        "UPDATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Visit record ID")
                                .string("patientName", "Patient name")
                                .integer("patientAge", "Patient age")
                                .stringEnum("patientGender", "Patient gender", GENDERS, false)
                                .stringEnum("visitType", "Visit type", VISIT_TYPES, false)
                                .string("visitDate", "Visit date (YYYY-MM-DD)")
                                .integer("institutionId", "Medical institution ID")
                                .string("institutionName", "Medical institution name")
                                .string("department", "Department")
                                .string("doctor", "Doctor")
                                .string("diagnosis", "Diagnosis")
                                .string("medicalContent", "Medical content / notes")
                                .string("dischargeDate", "Discharge date (YYYY-MM-DD)")
                                .string("dischargeDept", "Discharge department")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            VisitRecordResponse before = visitRecordService.getById(id);

                            UpdateVisitRecordRequest req = new UpdateVisitRecordRequest();
                            req.setPatientName(McpArgs.str(args, "patientName"));
                            req.setPatientAge(McpArgs.intVal(args, "patientAge", null));
                            req.setPatientGender(parseEnum(Gender.class, McpArgs.str(args, "patientGender"), "patientGender"));
                            req.setVisitType(parseEnum(VisitType.class, McpArgs.str(args, "visitType"), "visitType"));
                            req.setVisitDate(McpArgs.date(args, "visitDate"));
                            req.setInstitutionId(resolveInstitutionId(args, false));
                            req.setDepartment(McpArgs.str(args, "department"));
                            req.setDoctor(McpArgs.str(args, "doctor"));
                            req.setDiagnosis(McpArgs.str(args, "diagnosis"));
                            req.setMedicalContent(McpArgs.str(args, "medicalContent"));
                            req.setDischargeDate(McpArgs.date(args, "dischargeDate"));
                            req.setDischargeDept(McpArgs.str(args, "dischargeDept"));

                            VisitRecordResponse after = visitRecordService.update(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                ),
                new McpToolDefinition(
                        "add_visit_examination",
                        "Adds an imaging/physical examination report under a medical visit record.",
                        "medical",
                        "CREATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("visitId", "Parent visit record ID")
                                .stringRequired("name", "Examination name (e.g. CT, B超, 心电图)")
                                .string("examDate", "Examination date (YYYY-MM-DD)")
                                .string("description", "Examination findings / conclusion")
                                .build(),
                        (ctx, args) -> {
                            Long visitId = McpArgs.longRequired(args, "visitId");
                            CreateExaminationRequest req = new CreateExaminationRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setExamDate(McpArgs.date(args, "examDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitExaminationResponse created = examinationService.create(visitId, req);
                            return McpToolResult.of(created, String.valueOf(created.id()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "add_visit_lab_test",
                        "Adds a lab test report (e.g. blood test, biochemistry) under a medical visit record.",
                        "medical",
                        "CREATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("visitId", "Parent visit record ID")
                                .stringRequired("name", "Lab test name (e.g. 血常规, 肝功能)")
                                .string("testDate", "Test date (YYYY-MM-DD)")
                                .string("description", "Key lab test results / abnormal findings")
                                .build(),
                        (ctx, args) -> {
                            Long visitId = McpArgs.longRequired(args, "visitId");
                            CreateLabTestRequest req = new CreateLabTestRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setTestDate(McpArgs.date(args, "testDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitLabTestResponse created = labTestService.create(visitId, req);
                            return McpToolResult.of(created, String.valueOf(created.id()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "add_visit_prescription",
                        "Adds a prescription record under a medical visit record.",
                        "medical",
                        "CREATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("visitId", "Parent visit record ID")
                                .string("prescriptionDate", "Prescription date (YYYY-MM-DD)")
                                .string("description", "Prescription summary / medication instructions")
                                .build(),
                        (ctx, args) -> {
                            Long visitId = McpArgs.longRequired(args, "visitId");
                            CreatePrescriptionRequest req = new CreatePrescriptionRequest();
                            req.setPrescriptionDate(McpArgs.date(args, "prescriptionDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitPrescriptionResponse created = prescriptionService.create(visitId, req);
                            return McpToolResult.of(created, String.valueOf(created.id()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_visit_examination",
                        "Updates an existing examination report under a medical visit record.",
                        "medical",
                        "UPDATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Examination ID")
                                .string("name", "Examination name")
                                .string("examDate", "Examination date (YYYY-MM-DD)")
                                .string("description", "Examination findings / conclusion")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            CreateExaminationRequest req = new CreateExaminationRequest();
                            req.setName(McpArgs.str(args, "name"));
                            req.setExamDate(McpArgs.date(args, "examDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitExaminationResponse updated = examinationService.update(id, req);
                            return McpToolResult.of(updated, String.valueOf(id), null, updated);
                        }
                ),
                new McpToolDefinition(
                        "update_visit_lab_test",
                        "Updates an existing lab test report under a medical visit record.",
                        "medical",
                        "UPDATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Lab test ID")
                                .string("name", "Lab test name")
                                .string("testDate", "Test date (YYYY-MM-DD)")
                                .string("description", "Key lab test results / abnormal findings")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            CreateLabTestRequest req = new CreateLabTestRequest();
                            req.setName(McpArgs.str(args, "name"));
                            req.setTestDate(McpArgs.date(args, "testDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitLabTestResponse updated = labTestService.update(id, req);
                            return McpToolResult.of(updated, String.valueOf(id), null, updated);
                        }
                ),
                new McpToolDefinition(
                        "update_visit_prescription",
                        "Updates an existing prescription record under a medical visit record.",
                        "medical",
                        "UPDATE",
                        Set.of(McpScope.MEDICAL_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Prescription ID")
                                .string("prescriptionDate", "Prescription date (YYYY-MM-DD)")
                                .string("description", "Prescription summary / medication instructions")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            CreatePrescriptionRequest req = new CreatePrescriptionRequest();
                            req.setPrescriptionDate(McpArgs.date(args, "prescriptionDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            VisitPrescriptionResponse updated = prescriptionService.update(id, req);
                            return McpToolResult.of(updated, String.valueOf(id), null, updated);
                        }
                )
        );
    }

    private Map<String, Object> buildAggregatedDetail(Long id) {
        VisitRecordResponse record = visitRecordService.getById(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("visitRecord", record);
        result.put("examinations", examinationService.list(id, 0, 100).getContent());
        result.put("labTests", labTestService.list(id, 0, 100).getContent());
        result.put("prescriptions", prescriptionService.list(id, 0, 100).getContent());
        result.put("attachments", attachmentService.list(id));
        result.put("invoices", invoiceService.list(id));
        return result;
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value, String field) {
        if (value == null) return null;
        try {
            return Enum.valueOf(enumClass, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid " + field + ": " + value);
        }
    }

    private Long resolveInstitutionId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "institutionId");
        if (id != null) return id;
        String name = McpArgs.str(args, "institutionName");
        if (name != null) {
            List<MedicalInstitution> all = institutionRepository.findAll();
            return all.stream()
                    .filter(i -> i.getName() != null && i.getName().equalsIgnoreCase(name))
                    .map(MedicalInstitution::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Medical institution not found: '" + name + "'. Available: "
                                    + all.stream().map(MedicalInstitution::getName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either institutionId or institutionName is required");
        return null;
    }

    @Override
    public String module() {
        return "visit_record";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.MEDICAL_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        VisitRecordResponse rec = visitRecordService.getById(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("patientName", rec.patientName());
        details.put("visitType", rec.visitType());
        details.put("visitDate", rec.visitDate());
        details.put("institutionName", rec.institutionName());
        details.put("department", rec.department());
        details.put("diagnosis", rec.diagnosis());
        List<String> warnings = List.of(
                "Will permanently delete this medical visit record along with all associated examinations, lab tests, prescriptions, and attachments."
        );
        String title = rec.patientName() + " @ " + rec.institutionName() + " (" + rec.visitDate() + ")";
        return McpDeletePreview.allowed(title, details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return buildAggregatedDetail(id);
    }

    @Override
    public void executeDelete(Long id) {
        visitRecordService.delete(id);
    }
}
