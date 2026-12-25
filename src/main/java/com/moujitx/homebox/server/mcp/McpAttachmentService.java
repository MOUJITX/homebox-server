package com.moujitx.homebox.server.mcp;

import com.moujitx.homebox.server.dto.request.UpdateTicketTemplateRequest;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.VisitExamination;
import com.moujitx.homebox.server.entity.VisitLabTest;
import com.moujitx.homebox.server.entity.VisitPrescription;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.enums.VisitSourceType;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.VisitExaminationRepository;
import com.moujitx.homebox.server.repository.VisitLabTestRepository;
import com.moujitx.homebox.server.repository.VisitPrescriptionRepository;
import com.moujitx.homebox.server.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class McpAttachmentService {

    private static final long MAX_BASE64_BYTES = 15L * 1024 * 1024;
    private static final long MAX_URL_BYTES = 30L * 1024 * 1024;
    private static final int MAX_REDIRECTS = 3;
    private static final Tika TIKA = new Tika();

    private final FileService fileService;
    private final TripAttachmentService tripAttachmentService;
    private final TripPictureService tripPictureService;
    private final TicketTemplateService ticketTemplateService;
    private final InvoiceService invoiceService;
    private final AssetAttachmentService assetAttachmentService;
    private final AssetPictureService assetPictureService;
    private final SubscriptionRecordService subscriptionRecordService;
    private final GoodAttachmentService goodAttachmentService;
    private final GoodPictureService goodPictureService;
    private final BookService bookService;
    private final DocumentAttachmentService documentAttachmentService;
    private final VisitAttachmentService visitAttachmentService;
    private final VisitExaminationRepository visitExaminationRepository;
    private final VisitLabTestRepository visitLabTestRepository;
    private final VisitPrescriptionRepository visitPrescriptionRepository;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public McpToolResult uploadAttachment(
            McpContext context,
            String module,
            Long targetId,
            String sourceType,
            String url,
            String base64Data,
            String filename,
            String purpose
    ) throws Exception {
        context.requireScope(McpScope.FILES_WRITE.getCode());

        String mod = module.trim().toLowerCase(Locale.ROOT);
        String requiredModuleScope = resolveModuleWriteScope(mod);
        context.requireScope(requiredModuleScope);

        String normalizedPurpose = (purpose == null || purpose.isBlank())
                ? "attachment"
                : purpose.trim().toLowerCase(Locale.ROOT);
        String safeFilename = sanitizeFilename(filename, url);

        Path tempFile = Files.createTempFile("homebox-mcp-upload-", ".tmp");
        try {
            if ("url".equalsIgnoreCase(sourceType)) {
                if (url == null || url.isBlank()) {
                    throw new IllegalArgumentException("url is required when sourceType is 'url'");
                }
                downloadFromUrl(url.trim(), tempFile);
            } else if ("base64".equalsIgnoreCase(sourceType)) {
                if (base64Data == null || base64Data.isBlank()) {
                    throw new IllegalArgumentException("base64Data is required when sourceType is 'base64'");
                }
                decodeBase64ToFile(base64Data.trim(), tempFile);
            } else {
                throw new IllegalArgumentException("sourceType must be 'url' or 'base64'");
            }

            if (Files.size(tempFile) == 0) {
                throw new IllegalArgumentException("Uploaded file is empty");
            }

            String detectedMime;
            try (InputStream detectIn = Files.newInputStream(tempFile)) {
                detectedMime = TIKA.detect(detectIn, safeFilename);
            }
            try (TempFileMultipartFile multipartFile = new TempFileMultipartFile(tempFile, safeFilename, detectedMime)) {
                Object uploaded = dispatchUpload(mod, targetId, normalizedPurpose, multipartFile);
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("module", mod);
                result.put("targetId", targetId);
                result.put("purpose", normalizedPurpose);
                result.put("filename", safeFilename);
                result.put("contentType", detectedMime);
                result.put("size", multipartFile.getSize());
                result.put("record", uploaded);
                return McpToolResult.of(result, String.valueOf(targetId), null, result);
            }
        } finally {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
                // already cleaned up by TempFileMultipartFile
            }
        }
    }

    private Object dispatchUpload(String mod, Long targetId, String purpose, TempFileMultipartFile file) {
        return switch (mod) {
            case "trip" -> "picture".equals(purpose)
                    ? tripPictureService.upload(targetId, file)
                    : tripAttachmentService.upload(targetId, file);
            case "ticket_template" -> {
                FileRecord savedFile = fileService.upload(file);
                UpdateTicketTemplateRequest req = new UpdateTicketTemplateRequest();
                req.setBackgroundFileId(savedFile.getId());
                yield ticketTemplateService.update(targetId, req);
            }
            case "invoice" -> invoiceService.uploadAttachment(targetId, file);
            case "asset" -> "picture".equals(purpose)
                    ? assetPictureService.uploadPicture(targetId, file)
                    : assetAttachmentService.upload(targetId, file);
            case "subscription_record" -> subscriptionRecordService.uploadAttachment(targetId, file);
            case "good" -> "picture".equals(purpose)
                    ? goodPictureService.uploadPicture(targetId, file)
                    : goodAttachmentService.upload(targetId, file);
            case "book" -> {
                FileRecord savedFile = fileService.upload(file);
                yield bookService.uploadPicture(targetId, savedFile.getId());
            }
            case "document" -> documentAttachmentService.upload(targetId, file);
            case "visit" -> visitAttachmentService.upload(targetId, file, VisitSourceType.RECORD, targetId);
            case "visit_examination" -> {
                VisitExamination exam = visitExaminationRepository.findById(targetId)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit examination not found: " + targetId));
                yield visitAttachmentService.upload(exam.getVisit().getId(), file, VisitSourceType.EXAMINATION, targetId);
            }
            case "visit_lab_test" -> {
                VisitLabTest test = visitLabTestRepository.findById(targetId)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit lab test not found: " + targetId));
                yield visitAttachmentService.upload(test.getVisit().getId(), file, VisitSourceType.LAB_TEST, targetId);
            }
            case "visit_prescription" -> {
                VisitPrescription rx = visitPrescriptionRepository.findById(targetId)
                        .orElseThrow(() -> new ResourceNotFoundException("Visit prescription not found: " + targetId));
                yield visitAttachmentService.upload(rx.getVisit().getId(), file, VisitSourceType.PRESCRIPTION, targetId);
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported module for upload_attachment: " + mod
                            + ". Supported: trip, ticket_template, invoice, asset, subscription_record, good, book, document, visit, visit_examination, visit_lab_test, visit_prescription");
        };
    }

    private String resolveModuleWriteScope(String mod) {
        return switch (mod) {
            case "trip", "ticket_template" -> McpScope.TRIPS_WRITE.getCode();
            case "invoice" -> McpScope.INVOICES_WRITE.getCode();
            case "asset" -> McpScope.ASSETS_WRITE.getCode();
            case "subscription_record" -> McpScope.SUBSCRIPTIONS_WRITE.getCode();
            case "good" -> McpScope.GOODS_WRITE.getCode();
            case "book" -> McpScope.BOOKS_WRITE.getCode();
            case "document" -> McpScope.DOCUMENTS_WRITE.getCode();
            case "visit", "visit_examination", "visit_lab_test", "visit_prescription" -> McpScope.MEDICAL_WRITE.getCode();
            default -> throw new IllegalArgumentException("Unsupported module for upload_attachment: " + mod);
        };
    }

    private void downloadFromUrl(String rawUrl, Path target) throws Exception {
        URI currentUri = URI.create(rawUrl);
        for (int redirectCount = 0; redirectCount <= MAX_REDIRECTS; redirectCount++) {
            validateSafeExternalUri(currentUri);
            HttpRequest request = HttpRequest.newBuilder(currentUri)
                    .GET()
                    .timeout(Duration.ofSeconds(30))
                    .header("User-Agent", "HomeBox-MCP/1.0")
                    .build();

            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                try (InputStream ignored = response.body()) {
                    // close redirect body
                }
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null || location.isBlank()) {
                    throw new IllegalArgumentException("Redirect response missing Location header");
                }
                currentUri = currentUri.resolve(location);
                continue;
            }
            if (status < 200 || status >= 300) {
                try (InputStream ignored = response.body()) {
                    // close error body
                }
                throw new IllegalArgumentException("Failed to download URL (HTTP " + status + ")");
            }
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(target)) {
                copyWithLimit(in, out, MAX_URL_BYTES);
            }
            return;
        }
        throw new IllegalArgumentException("Too many redirects while downloading URL");
    }

    private void validateSafeExternalUri(URI uri) throws UnknownHostException {
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("Only http and https URLs are allowed");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("URL must include a valid host");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")) {
            throw new IllegalArgumentException("Access to local/internal hosts is forbidden");
        }
        InetAddress[] addresses = InetAddress.getAllByName(host);
        if (addresses.length == 0) {
            throw new IllegalArgumentException("Unable to resolve host: " + host);
        }
        for (InetAddress addr : addresses) {
            if (isPrivateOrReservedAddress(addr)) {
                throw new IllegalArgumentException("Access to private or reserved IP address is forbidden: " + host);
            }
        }
    }

    private boolean isPrivateOrReservedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            // 100.64.0.0/10 (CGNAT) and 0.0.0.0/8
            if (b0 == 0 || (b0 == 100 && b1 >= 64 && b1 <= 127)) {
                return true;
            }
        } else if (bytes.length == 16) {
            int b0 = bytes[0] & 0xFF;
            // fc00::/7 Unique Local Address
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private void decodeBase64ToFile(String rawBase64, Path target) throws IOException {
        String payload = rawBase64;
        int commaIdx = payload.indexOf(',');
        if (payload.startsWith("data:") && commaIdx > 0) {
            payload = payload.substring(commaIdx + 1);
        }
        String compact = payload.replaceAll("\\s+", "");
        long estimatedSize = (compact.length() * 3L) / 4L;
        if (estimatedSize > MAX_BASE64_BYTES) {
            throw new IllegalArgumentException("Base64 payload exceeds maximum allowed size of 15MB");
        }
        try (InputStream decoded = Base64.getDecoder().wrap(new ByteArrayInputStream(compact.getBytes(StandardCharsets.US_ASCII)));
             OutputStream out = Files.newOutputStream(target)) {
            copyWithLimit(decoded, out, MAX_BASE64_BYTES);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid base64 data: " + e.getMessage());
        }
    }

    private void copyWithLimit(InputStream in, OutputStream out, long maxBytes) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IllegalArgumentException("File exceeds maximum allowed size (" + (maxBytes / (1024 * 1024)) + "MB)");
            }
            out.write(buffer, 0, read);
        }
    }

    private String sanitizeFilename(String filename, String url) {
        String candidate = filename;
        if ((candidate == null || candidate.isBlank()) && url != null) {
            try {
                String path = URI.create(url).getPath();
                if (path != null && path.contains("/")) {
                    candidate = path.substring(path.lastIndexOf('/') + 1);
                }
            } catch (Exception ignored) {
                // fallback below
            }
        }
        if (candidate == null || candidate.isBlank()) {
            return "upload.bin";
        }
        candidate = candidate.replace("\\", "/");
        if (candidate.contains("/")) {
            candidate = candidate.substring(candidate.lastIndexOf('/') + 1);
        }
        candidate = candidate.trim();
        return candidate.isEmpty() ? "upload.bin" : candidate;
    }
}
