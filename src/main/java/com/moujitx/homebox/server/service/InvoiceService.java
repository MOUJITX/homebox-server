package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.request.CreateInvoiceRequest;
import com.moujitx.homebox.server.dto.request.UpdateInvoiceRequest;
import com.moujitx.homebox.server.dto.response.BoundAssetResponse;
import com.moujitx.homebox.server.dto.response.BoundBookResponse;
import com.moujitx.homebox.server.dto.response.BoundDocumentResponse;
import com.moujitx.homebox.server.dto.response.BoundSubscriptionResponse;
import com.moujitx.homebox.server.dto.response.BoundTripResponse;
import com.moujitx.homebox.server.dto.response.BoundVisitResponse;
import com.moujitx.homebox.server.dto.response.InvoiceAttachmentResponse;
import com.moujitx.homebox.server.dto.response.InvoiceDetailResponse;
import com.moujitx.homebox.server.dto.response.InvoiceParseResponse;
import com.moujitx.homebox.server.dto.response.InvoiceResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.Invoice;
import com.moujitx.homebox.server.entity.InvoiceAttachment;
import com.moujitx.homebox.server.enums.InvoiceStatus;
import com.moujitx.homebox.server.enums.InvoiceType;
import com.moujitx.homebox.server.exception.ResourceAlreadyExistsException;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.AssetInvoiceRepository;
import com.moujitx.homebox.server.repository.BookInvoiceRepository;
import com.moujitx.homebox.server.repository.DocumentInvoiceRepository;
import com.moujitx.homebox.server.repository.InvoiceAttachmentRepository;
import com.moujitx.homebox.server.repository.InvoiceRepository;
import com.moujitx.homebox.server.repository.SubscriptionRecordInvoiceRepository;
import com.moujitx.homebox.server.repository.TripInvoiceRepository;
import com.moujitx.homebox.server.repository.VisitInvoiceRepository;
import com.moujitx.homebox.server.util.StringUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceService {

    /** Version of the server side preview renderer. Bump it to regenerate stored previews. */
    private static final int PREVIEW_VERSION = 3;

    private final InvoiceRepository invoiceRepository;
    private final InvoiceAttachmentRepository attachmentRepository;
    private final AssetInvoiceRepository assetInvoiceRepository;
    private final BookInvoiceRepository bookInvoiceRepository;
    private final DocumentInvoiceRepository documentInvoiceRepository;
    private final SubscriptionRecordInvoiceRepository subscriptionRecordInvoiceRepository;
    private final VisitInvoiceRepository visitInvoiceRepository;
    private final TripInvoiceRepository tripInvoiceRepository;
    private final FileService fileService;
    private final InvoiceParseService invoiceParseService;

    @Transactional(readOnly = true)
    public Page<InvoiceResponse> getInvoices(String search, InvoiceType invoiceType, InvoiceStatus invoiceStatus,
            String buyerName, String sellerName, Pageable pageable) {
        String searchParam = StringUtil.normalizeSearch(search);
        Page<InvoiceResponse> page = invoiceRepository.findWithFilters(searchParam, invoiceType, invoiceStatus,
                buyerName, sellerName, pageable);

        if (!page.isEmpty()) {
            List<Long> invoiceIds = page.getContent().stream()
                    .map(InvoiceResponse::getId)
                    .toList();

            Map<Long, List<BoundAssetResponse>> assetsByInvoice = assetInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            ai -> ai.getInvoice().getId(),
                            Collectors.mapping(BoundAssetResponse::from, Collectors.toList())));

            Map<Long, List<BoundSubscriptionResponse>> subscriptionsByInvoice = subscriptionRecordInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            si -> si.getInvoice().getId(),
                            Collectors.mapping(BoundSubscriptionResponse::from, Collectors.toList())));

            Map<Long, List<BoundVisitResponse>> visitsByInvoice = visitInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            vi -> vi.getInvoice().getId(),
                            Collectors.mapping(BoundVisitResponse::from, Collectors.toList())));

            Map<Long, List<BoundDocumentResponse>> documentsByInvoice = documentInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            di -> di.getInvoice().getId(),
                            Collectors.mapping(BoundDocumentResponse::from, Collectors.toList())));

            Map<Long, List<BoundTripResponse>> tripsByInvoice = tripInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            ti -> ti.getInvoice().getId(),
                            Collectors.mapping(BoundTripResponse::from, Collectors.toList())));

            Map<Long, List<BoundBookResponse>> booksByInvoice = bookInvoiceRepository
                    .findByInvoiceIdIn(invoiceIds).stream()
                    .collect(Collectors.groupingBy(
                            bi -> bi.getInvoice().getId(),
                            Collectors.mapping(BoundBookResponse::from, Collectors.toList())));

            page.getContent().forEach(r -> {
                List<BoundAssetResponse> assets = assetsByInvoice.getOrDefault(r.getId(), List.of());
                r.setAssets(assets);
                List<BoundSubscriptionResponse> subscriptions = subscriptionsByInvoice.getOrDefault(r.getId(), List.of());
                r.setSubscriptions(subscriptions);
                List<BoundVisitResponse> visits = visitsByInvoice.getOrDefault(r.getId(), List.of());
                r.setVisits(visits);
                List<BoundDocumentResponse> documents = documentsByInvoice.getOrDefault(r.getId(), List.of());
                r.setDocuments(documents);
                List<BoundTripResponse> trips = tripsByInvoice.getOrDefault(r.getId(), List.of());
                r.setTrips(trips);
                List<BoundBookResponse> books = booksByInvoice.getOrDefault(r.getId(), List.of());
                r.setBooks(books);
            });
        }

        return page;
    }

    @Transactional
    public InvoiceDetailResponse getInvoiceById(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + id));

        if (invoice.getFile() != null && needsPreviewRegeneration(invoice)) {
            generateAndSavePreview(invoice);
        }

        List<BoundAssetResponse> boundAssets = assetInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundAssetResponse::from)
                .toList();

        List<BoundSubscriptionResponse> boundSubscriptions = subscriptionRecordInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundSubscriptionResponse::from)
                .toList();

        List<BoundVisitResponse> boundVisits = visitInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundVisitResponse::from)
                .toList();

        List<BoundDocumentResponse> boundDocuments = documentInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundDocumentResponse::from)
                .toList();

        List<BoundTripResponse> boundTrips = tripInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundTripResponse::from)
                .toList();

        List<BoundBookResponse> boundBooks = bookInvoiceRepository.findByInvoiceId(id).stream()
                .map(BoundBookResponse::from)
                .toList();

        InvoiceDetailResponse detail = InvoiceDetailResponse.from(invoice, boundAssets);
        detail.setSubscriptions(boundSubscriptions);
        detail.setVisits(boundVisits);
        detail.setDocuments(boundDocuments);
        detail.setTrips(boundTrips);
        detail.setBooks(boundBooks);
        return detail;
    }

    @Transactional
    public InvoiceDetailResponse createInvoice(CreateInvoiceRequest request) {
        if (request.getInvoiceNumber() != null && !request.getInvoiceNumber().isBlank()
                && invoiceRepository.existsByInvoiceNumber(request.getInvoiceNumber())) {
            throw new ResourceAlreadyExistsException("Invoice number already exists: " + request.getInvoiceNumber());
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(request.getInvoiceNumber());
        invoice.setInvoiceDate(request.getInvoiceDate());
        invoice.setInvoiceType(request.getInvoiceType());
        invoice.setInvoiceStatus(
                request.getInvoiceStatus() != null ? request.getInvoiceStatus() : InvoiceStatus.NORMAL);
        invoice.setSellerName(request.getSellerName());
        invoice.setSellerTaxId(request.getSellerTaxId());
        invoice.setBuyerName(request.getBuyerName());
        invoice.setBuyerTaxId(request.getBuyerTaxId());
        invoice.setAmount(request.getAmount());
        invoice.setTaxAmount(request.getTaxAmount());
        invoice.setTotalAmount(request.getTotalAmount());
        invoice.setRemark(request.getRemark());
        invoice.setPreviewImage(request.getPreviewImage());
        if (request.getPreviewImage() != null) {
            invoice.setPreviewVersion(PREVIEW_VERSION);
        }

        if (request.getFileId() != null) {
            FileRecord file = fileService.getFileById(request.getFileId());
            invoice.setFile(file);
        }

        Invoice saved = invoiceRepository.save(invoice);
        return InvoiceDetailResponse.from(saved);
    }

    @Transactional
    public InvoiceParseResponse parseInvoice(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传的发票文件不能为空");
        }
        if (!invoiceParseService.isSupportedInvoiceFile(file.getOriginalFilename(), file.getContentType())) {
            throw new IllegalArgumentException("不支持的发票文件格式：" + file.getOriginalFilename() + "（仅支持 PDF、OFD、XML 或常见图片格式）");
        }
        try {
            FileRecord fileRecord = fileService.upload(file);
            byte[] content = fileService.loadFileContent(fileRecord);
            InvoiceParseResponse result = invoiceParseService.parse(
                    content, fileRecord.getOriginalFilename(), fileRecord.getContentType());
            result.setFileId(fileRecord.getId());
            result.setFileUrl(com.moujitx.homebox.server.util.OssUrlBuilder.build(
                    fileRecord.getStoredFilename(), fileRecord.getOriginalFilename()));
            result.setFileContentType(fileRecord.getContentType());
            return result;
        } catch (ResourceNotFoundException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("发票上传或解析失败：" + e.getMessage(), e);
        }
    }

    @Transactional
    public InvoiceDetailResponse updateInvoice(Long id, UpdateInvoiceRequest request) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + id));

        if (request.getInvoiceNumber() != null) {
            if (!request.getInvoiceNumber().isBlank()
                    && invoiceRepository.existsByInvoiceNumberAndIdNot(request.getInvoiceNumber(), id)) {
                throw new ResourceAlreadyExistsException(
                        "Invoice number already exists: " + request.getInvoiceNumber());
            }
            invoice.setInvoiceNumber(request.getInvoiceNumber());
        }
        if (request.getInvoiceDate() != null)
            invoice.setInvoiceDate(request.getInvoiceDate());
        if (request.getInvoiceType() != null)
            invoice.setInvoiceType(request.getInvoiceType());
        if (request.getInvoiceStatus() != null)
            invoice.setInvoiceStatus(request.getInvoiceStatus());
        if (request.getSellerName() != null)
            invoice.setSellerName(request.getSellerName());
        if (request.getSellerTaxId() != null)
            invoice.setSellerTaxId(request.getSellerTaxId());
        if (request.getBuyerName() != null)
            invoice.setBuyerName(request.getBuyerName());
        if (request.getBuyerTaxId() != null)
            invoice.setBuyerTaxId(request.getBuyerTaxId());
        if (request.getAmount() != null)
            invoice.setAmount(request.getAmount());
        if (request.getTaxAmount() != null)
            invoice.setTaxAmount(request.getTaxAmount());
        if (request.getTotalAmount() != null)
            invoice.setTotalAmount(request.getTotalAmount());
        if (request.getRemark() != null)
            invoice.setRemark(request.getRemark().isEmpty() ? null : request.getRemark());

        Invoice saved = invoiceRepository.save(invoice);
        return InvoiceDetailResponse.from(saved);
    }

    @Transactional
    public void deleteInvoice(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + id));

        Long invoiceFileId = invoice.getFile() != null ? invoice.getFile().getId() : null;
        List<Long> attachmentFileIds = invoice.getAttachments().stream()
                .map(a -> a.getFile().getId())
                .toList();

        invoiceRepository.delete(invoice);

        for (Long fileId : attachmentFileIds) {
            fileService.deleteIfUnused(fileId);
        }

        if (invoiceFileId != null) {
            fileService.deleteIfUnused(invoiceFileId);
        }
    }

    @Transactional
    public InvoiceAttachmentResponse uploadAttachment(Long invoiceId, MultipartFile file) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));

        FileRecord fileRecord = fileService.upload(file);

        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setInvoice(invoice);
        attachment.setFile(fileRecord);

        return InvoiceAttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional
    public InvoiceAttachmentResponse linkAttachment(Long invoiceId, Long fileId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));

        FileRecord fileRecord = fileService.getFileById(fileId);

        InvoiceAttachment attachment = new InvoiceAttachment();
        attachment.setInvoice(invoice);
        attachment.setFile(fileRecord);

        return InvoiceAttachmentResponse.from(attachmentRepository.save(attachment));
    }

    @Transactional
    public List<InvoiceAttachmentResponse> sync(Long invoiceId, List<Long> fileIds) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));

        List<Long> desired = fileIds == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(fileIds));
        List<InvoiceAttachment> existing = attachmentRepository.findByInvoiceId(invoiceId);

        // remove unlisted
        for (InvoiceAttachment a : existing) {
            if (!desired.contains(a.getFile().getId())) {
                Long fileId = a.getFile().getId();
                attachmentRepository.delete(a);
                fileService.deleteIfUnused(fileId);
            }
        }

        // link missing
        Set<Long> existingFileIds = existing.stream()
                .map(a -> a.getFile().getId())
                .collect(Collectors.toSet());

        for (Long fileId : desired) {
            if (existingFileIds.contains(fileId)) continue;
            FileRecord fileRecord = fileService.getFileById(fileId);
            InvoiceAttachment attachment = new InvoiceAttachment();
            attachment.setInvoice(invoice);
            attachment.setFile(fileRecord);
            attachmentRepository.save(attachment);
        }

        return attachmentRepository.findByInvoiceId(invoiceId).stream()
                .map(InvoiceAttachmentResponse::from)
                .toList();
    }

    @Transactional
    public void deleteAttachment(Long invoiceId, Long attachmentId) {
        if (!invoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("Invoice not found with id: " + invoiceId);
        }

        InvoiceAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));

        if (!attachment.getInvoice().getId().equals(invoiceId)) {
            throw new ResourceNotFoundException(
                    "Attachment not found with id: " + attachmentId + " for invoice: " + invoiceId);
        }

        Long fileId = attachment.getFile().getId();
        attachmentRepository.delete(attachment);
        fileService.deleteIfUnused(fileId);
    }

    public FileRecord getInvoiceFile(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
        if (invoice.getFile() == null) {
            throw new ResourceNotFoundException("No file associated with invoice id: " + invoiceId);
        }
        return invoice.getFile();
    }

    public FileRecord getAttachmentFile(Long invoiceId, Long attachmentId) {
        if (!invoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("Invoice not found with id: " + invoiceId);
        }
        InvoiceAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found with id: " + attachmentId));
        if (!attachment.getInvoice().getId().equals(invoiceId)) {
            throw new ResourceNotFoundException(
                    "Attachment not found with id: " + attachmentId + " for invoice: " + invoiceId);
        }
        return attachment.getFile();
    }

    private void generateAndSavePreview(Invoice invoice) {
        try {
            FileRecord file = invoice.getFile();
            if (file == null) {
                return;
            }

            boolean isPdf = isPdfFile(file);
            boolean isOfd = isOfdFile(file);
            if (!isPdf && !isOfd) {
                return;
            }

            byte[] content = fileService.loadFileContent(file);
            String previewImage = isPdf
                    ? invoiceParseService.renderPdfPreview(content)
                    : invoiceParseService.renderOfdPreview(content);

            if (previewImage != null) {
                invoice.setPreviewImage(previewImage);
                invoice.setPreviewVersion(PREVIEW_VERSION);
                invoiceRepository.save(invoice);
            }
        } catch (Exception e) {
            log.warn("Failed to auto-generate preview for invoice {}", invoice.getId(), e);
        }
    }

    /**
     * Stored previews are regenerated when they were rendered by an older preview version. This
     * covers invoices whose preview was rendered before bundled CJK fallback fonts or rendering
     * fixes were introduced.
     */
    private boolean needsPreviewRegeneration(Invoice invoice) {
        FileRecord file = invoice.getFile();
        if (file == null || (!isPdfFile(file) && !isOfdFile(file))) {
            return false;
        }
        Integer version = invoice.getPreviewVersion();
        return invoice.getPreviewImage() == null || version == null || version < PREVIEW_VERSION;
    }

    private static boolean isPdfFile(FileRecord file) {
        String contentType = file.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("pdf")) {
            return true;
        }
        String filename = file.getOriginalFilename();
        return filename != null && filename.toLowerCase().endsWith(".pdf");
    }

    private static boolean isOfdFile(FileRecord file) {
        String contentType = file.getContentType();
        if (contentType != null && contentType.toLowerCase().contains("ofd")) {
            return true;
        }
        String filename = file.getOriginalFilename();
        return filename != null && filename.toLowerCase().endsWith(".ofd");
    }
}
