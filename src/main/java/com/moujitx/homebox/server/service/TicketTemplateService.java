package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.request.CreateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.request.UpdateTicketTemplateRequest;
import com.moujitx.homebox.server.dto.response.TicketTemplateResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.exception.OperationNotAllowedException;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.FileRecordRepository;
import com.moujitx.homebox.server.repository.TicketTemplateRepository;
import com.moujitx.homebox.server.repository.TripRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TicketTemplateService {

    private final TicketTemplateRepository templateRepository;
    private final TripRecordRepository tripRecordRepository;
    private final FileRecordRepository fileRecordRepository;

    @Transactional(readOnly = true)
    public List<TicketTemplateResponse> list(TripType tripType) {
        List<TicketTemplate> templates = tripType != null
                ? templateRepository.findByTripTypeOrderByBuiltInDescIsDefaultDescIdAsc(tripType)
                : templateRepository.findAllByOrderByBuiltInDescIsDefaultDescIdAsc();
        return templates.stream().map(TicketTemplateResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TicketTemplateResponse getById(Long id) {
        return TicketTemplateResponse.from(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public FileRecord getBackgroundFile(Long id) {
        TicketTemplate template = findOrThrow(id);
        if (template.getBackgroundFile() == null) {
            throw new ResourceNotFoundException("No background image for template: " + id);
        }
        return template.getBackgroundFile();
    }

    @Transactional
    public TicketTemplateResponse create(CreateTicketTemplateRequest request) {
        TicketTemplate template = new TicketTemplate();
        template.setName(request.getName().trim());
        template.setTripType(request.getTripType());
        template.setBuiltIn(false);
        template.setAspectRatio(request.getAspectRatio() != null ? request.getAspectRatio() : 1.5);
        template.setBackgroundColor(request.getBackgroundColor());
        template.setLayoutConfig(request.getLayoutConfig());
        template.setDescription(request.getDescription());

        if (request.getBackgroundFileId() != null) {
            FileRecord file = fileRecordRepository.findById(request.getBackgroundFileId())
                    .orElseThrow(() -> new ResourceNotFoundException("File not found: " + request.getBackgroundFileId()));
            template.setBackgroundFile(file);
        }

        boolean makeDefault = Boolean.TRUE.equals(request.getIsDefault());
        if (makeDefault) {
            clearDefaultForType(request.getTripType());
        }
        template.setDefault(makeDefault);

        return TicketTemplateResponse.from(templateRepository.save(template));
    }

    @Transactional
    public TicketTemplateResponse update(Long id, UpdateTicketTemplateRequest request) {
        TicketTemplate template = findOrThrow(id);

        if (request.getName() != null && !request.getName().isBlank()) {
            template.setName(request.getName().trim());
        }
        if (request.getTripType() != null && !template.isBuiltIn()) {
            template.setTripType(request.getTripType());
        }
        if (request.getAspectRatio() != null) {
            template.setAspectRatio(request.getAspectRatio());
        }
        if (request.getBackgroundColor() != null) {
            template.setBackgroundColor(request.getBackgroundColor());
        }
        if (Boolean.TRUE.equals(request.getClearBackgroundFile())) {
            template.setBackgroundFile(null);
        } else if (request.getBackgroundFileId() != null) {
            FileRecord file = fileRecordRepository.findById(request.getBackgroundFileId())
                    .orElseThrow(() -> new ResourceNotFoundException("File not found: " + request.getBackgroundFileId()));
            template.setBackgroundFile(file);
        }
        if (request.getLayoutConfig() != null && !request.getLayoutConfig().isBlank()) {
            template.setLayoutConfig(request.getLayoutConfig());
        }
        if (request.getDescription() != null) {
            template.setDescription(request.getDescription());
        }
        if (request.getIsDefault() != null) {
            if (request.getIsDefault()) {
                clearDefaultForType(template.getTripType());
            }
            template.setDefault(request.getIsDefault());
        }

        return TicketTemplateResponse.from(templateRepository.save(template));
    }

    @Transactional
    public TicketTemplateResponse resetBuiltIn(Long id) {
        TicketTemplate template = findOrThrow(id);
        if (!template.isBuiltIn() || template.getTemplateKey() == null) {
            throw new OperationNotAllowedException("Only built-in ticket templates can be reset to defaults");
        }
        switch (template.getTemplateKey()) {
            case com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.KEY_TRAIN_BLUE -> {
                template.setAspectRatio(1.59);
                template.setBackgroundColor("#e4f4fa");
                template.setLayoutConfig(com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.trainBlueLayout());
            }
            case com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.KEY_TRAIN_RED -> {
                template.setAspectRatio(1.59);
                template.setBackgroundColor("#f9d6d3");
                template.setLayoutConfig(com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.trainRedLayout());
            }
            case com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.KEY_TRAIN_WHITE -> {
                template.setAspectRatio(0.535);
                template.setBackgroundColor("#fafafa");
                template.setLayoutConfig(com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.trainWhiteLayout());
            }
            case com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.KEY_FLIGHT_DEFAULT -> {
                template.setAspectRatio(2.4);
                template.setBackgroundColor("#ffffff");
                template.setLayoutConfig(com.moujitx.homebox.server.initializer.BuiltInTicketTemplates.flightDefaultLayout());
            }
            default -> throw new OperationNotAllowedException("Unknown built-in template key: " + template.getTemplateKey());
        }
        template.setBackgroundFile(null);
        return TicketTemplateResponse.from(templateRepository.save(template));
    }

    @Transactional
    public TicketTemplateResponse duplicate(Long id, String customName) {
        TicketTemplate source = findOrThrow(id);
        TicketTemplate copy = new TicketTemplate();
        String name = (customName != null && !customName.isBlank())
                ? customName.trim()
                : source.getName() + " (副本)";
        copy.setName(name);
        copy.setTripType(source.getTripType());
        copy.setBuiltIn(false);
        copy.setDefault(false);
        copy.setAspectRatio(source.getAspectRatio());
        copy.setBackgroundColor(source.getBackgroundColor());
        copy.setBackgroundFile(source.getBackgroundFile());
        copy.setLayoutConfig(source.getLayoutConfig());
        copy.setDescription(source.getDescription());
        return TicketTemplateResponse.from(templateRepository.save(copy));
    }

    @Transactional
    public TicketTemplateResponse setDefault(Long id) {
        TicketTemplate template = findOrThrow(id);
        clearDefaultForType(template.getTripType());
        template.setDefault(true);
        return TicketTemplateResponse.from(templateRepository.save(template));
    }

    @Transactional
    public void delete(Long id) {
        TicketTemplate template = findOrThrow(id);
        if (template.isBuiltIn()) {
            throw new OperationNotAllowedException("Built-in ticket templates cannot be deleted");
        }
        if (tripRecordRepository.existsByTemplateId(id)) {
            throw new OperationNotAllowedException("Ticket template is in use by existing trip records");
        }
        templateRepository.delete(template);
    }

    public TicketTemplate resolveTemplate(Long templateId, TripType tripType) {
        if (templateId != null) {
            return findOrThrow(templateId);
        }
        return templateRepository.findFirstByTripTypeAndIsDefaultTrue(tripType)
                .or(() -> templateRepository.findFirstByTripTypeOrderByBuiltInDescIdAsc(tripType))
                .orElse(null);
    }

    private void clearDefaultForType(TripType tripType) {
        List<TicketTemplate> existing = templateRepository.findByTripTypeOrderByBuiltInDescIsDefaultDescIdAsc(tripType);
        for (TicketTemplate t : existing) {
            if (t.isDefault()) {
                t.setDefault(false);
                templateRepository.save(t);
            }
        }
    }

    private TicketTemplate findOrThrow(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket template not found with id: " + id));
    }
}
