package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.TripParseResponse;
import com.moujitx.homebox.server.entity.FileRecord;
import com.moujitx.homebox.server.entity.Invoice;
import com.moujitx.homebox.server.entity.TicketTemplate;
import com.moujitx.homebox.server.enums.TripType;
import com.moujitx.homebox.server.exception.AiRecognitionException;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.repository.InvoiceRepository;
import com.moujitx.homebox.server.util.OssUrlBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.ofdrw.reader.ContentExtractor;
import org.ofdrw.reader.OFDReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import tools.jackson.databind.ObjectMapper;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class TripParseService {

    private final AiService aiService;
    private final DocumentRenderService documentRenderService;
    private final TicketTemplateService templateService;
    private final InvoiceRepository invoiceRepository;
    private final FileService fileService;
    private final ObjectMapper objectMapper;

    @Transactional
    public TripParseResponse parseUploadedFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传的行程文件不能为空");
        }
        String filename = file.getOriginalFilename();
        String contentType = file.getContentType();
        if (documentRenderService.isSupportedImage(filename, contentType)) {
            FileRecord savedFile = fileService.upload(file);
            byte[] content = fileService.loadFileContent(savedFile);
            TripParseResponse result = parseImage(content, savedFile.getContentType(), savedFile.getOriginalFilename());
            result.setPictureFileId(savedFile.getId());
            result.setPictureUrl(OssUrlBuilder.build(savedFile.getStoredFilename(), savedFile.getOriginalFilename()));
            result.setPictureOriginalFilename(savedFile.getOriginalFilename());
            return attachSuggestedTemplate(result);
        }
        return parseFile(file.getBytes(), filename, contentType);
    }

    public TripParseResponse parseFile(byte[] content, String filename) {
        return parseFile(content, filename, null);
    }

    public TripParseResponse parseFile(byte[] content, String filename, String contentType) {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        TripParseResponse result;
        if (lower.endsWith(".ofd")) {
            result = parseOfd(content);
        } else if (lower.endsWith(".pdf")) {
            result = parsePdf(content);
        } else if (lower.endsWith(".xml")) {
            result = parseXbrlXml(content);
            if (result == null) {
                try {
                    result = aiService.extractTripInfo(new String(content, StandardCharsets.UTF_8));
                } catch (AiRecognitionException e) {
                    result = new TripParseResponse();
                    result.setParseError(e.getMessage());
                }
            }
        } else if (documentRenderService.isSupportedImage(filename, contentType)) {
            result = parseImage(content, contentType, filename);
        } else {
            throw new IllegalArgumentException("不支持的行程文件格式：" + filename + "（仅支持 OFD、PDF、XML 或常见图片格式）");
        }
        return attachSuggestedTemplate(result);
    }

    public TripParseResponse parseText(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("行程文本不能为空");
        }
        try {
            return attachSuggestedTemplate(aiService.extractTripInfo(text));
        } catch (AiRecognitionException e) {
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        }
    }

    public TripParseResponse parseFromInvoice(Long invoiceId) {
        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found with id: " + invoiceId));
        FileRecord file = invoice.getFile();
        if (file == null) {
            throw new ResourceNotFoundException("Invoice has no associated file: " + invoiceId);
        }
        byte[] content = fileService.loadFileContent(file);
        TripParseResponse result = parseFile(content, file.getOriginalFilename(), file.getContentType());
        result.setSourceInvoiceId(invoiceId);
        return result;
    }

    private TripParseResponse parseImage(byte[] content, String contentType, String filename) {
        try {
            String dataUri = documentRenderService.prepareImageForAi(content, contentType, filename);
            return aiService.extractTripInfoFromImages(List.of(dataUri));
        } catch (AiRecognitionException e) {
            log.warn("AI trip image extraction failed: {}", e.getMessage());
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("Trip image parsing failed", e);
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError("行程图片解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private TripParseResponse parseOfd(byte[] content) {
        // 1. Try direct XBRL attachment extraction (100% accurate for Chinese railway & aviation e-tickets)
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName().toLowerCase(Locale.ROOT);
                if (name.contains("attachs/") && name.endsWith(".xml") && !name.endsWith("attachments.xml")) {
                    byte[] xmlBytes = zis.readAllBytes();
                    TripParseResponse xbrlResult = parseXbrlXml(xmlBytes);
                    if (xbrlResult != null) {
                        return xbrlResult;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("OFD XBRL inspection fell back to text extraction", e);
        }

        // 2. Fallback to OFD text extraction + AI, or image rendering if no meaningful text
        try (OFDReader reader = new OFDReader(new ByteArrayInputStream(content))) {
            ContentExtractor extractor = new ContentExtractor(reader);
            List<String> lines = extractor.extractAll();
            String text = String.join("\n", lines);
            if (documentRenderService.hasMeaningfulText(text)) {
                return aiService.extractTripInfo(text);
            }
            log.info("Trip OFD has no extractable text, falling back to image-based AI recognition");
            List<String> pageImages = documentRenderService.renderOfdPagesForAi(
                    reader, DocumentRenderService.DEFAULT_MAX_AI_PAGES);
            if (pageImages.isEmpty()) {
                TripParseResponse fallback = new TripParseResponse();
                fallback.setParseError("OFD 文件无法提取文本且渲染图片失败");
                return fallback;
            }
            return aiService.extractTripInfoFromImages(pageImages);
        } catch (AiRecognitionException e) {
            log.warn("AI OFD trip extraction failed: {}", e.getMessage());
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("OFD trip parsing failed", e);
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError("OFD 行程文件解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private TripParseResponse parsePdf(byte[] content) {
        try (PDDocument doc = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            if (documentRenderService.hasMeaningfulText(text)) {
                return aiService.extractTripInfo(text);
            }
            log.info("Trip PDF has no extractable text, falling back to image-based AI recognition");
            List<String> pageImages = documentRenderService.renderPdfPagesForAi(
                    doc, DocumentRenderService.DEFAULT_MAX_AI_PAGES);
            if (pageImages.isEmpty()) {
                TripParseResponse fallback = new TripParseResponse();
                fallback.setParseError("PDF 文件无法提取文本且渲染图片失败");
                return fallback;
            }
            return aiService.extractTripInfoFromImages(pageImages);
        } catch (AiRecognitionException e) {
            log.warn("AI PDF trip extraction failed: {}", e.getMessage());
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("PDF trip parsing failed", e);
            TripParseResponse fallback = new TripParseResponse();
            fallback.setParseError("PDF 行程文件解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private TripParseResponse parseXbrlXml(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xmlBytes));
            String rootText = doc.getDocumentElement().getNodeName();
            if (!rootText.toLowerCase(Locale.ROOT).contains("xbrl")) {
                return null;
            }

            // Railway electronic ticket (rai:* taxonomy)
            if (hasTag(doc, "TrainNumber") || hasTag(doc, "ElectronicInvoiceRailwayETicketNumber")) {
                return parseRailwayXbrl(doc);
            }

            // Air transport receipt (atr:* taxonomy)
            if (hasTag(doc, "Flight") || hasTag(doc, "ElectronicInvoiceAirTransportReceiptNumber")) {
                return parseAviationXbrl(doc);
            }
        } catch (Exception e) {
            log.debug("XML is not a recognized trip XBRL document", e);
        }
        return null;
    }

    private TripParseResponse parseRailwayXbrl(Document doc) {
        TripParseResponse r = new TripParseResponse();
        r.setTripType(TripType.TRAIN);
        r.setDeparturePlace(stripTrailingStation(getTagText(doc, "DepartureStation")));
        r.setDepartureCode(getTagText(doc, "PhonicsOfDepartureStation"));
        r.setArrivalPlace(stripTrailingStation(getTagText(doc, "DestinationStation")));
        r.setArrivalCode(getTagText(doc, "PhonicsOfDestinationStation"));
        r.setCarrierNumber(getTagText(doc, "TrainNumber"));
        r.setCarrierName("中国铁路");
        r.setDepartureTime(parseDateTime(getTagText(doc, "TravelDate"), getTagText(doc, "DepartureTime")));
        r.setSeatClass(getTagText(doc, "SeatLevel"));

        String carriage = getTagText(doc, "Carriage");
        String seat = getTagText(doc, "Seat");
        String combinedSeat = ((carriage != null ? carriage : "") + (seat != null ? seat : "")).trim();
        r.setSeatNumber(combinedSeat.isEmpty() ? null : combinedSeat);

        r.setPassengerName(getTagText(doc, "Name"));
        r.setPassengerIdNo(getTagText(doc, "IdNumber"));
        r.setPrice(parseBigDecimal(getTagText(doc, "Fare")));
        r.setTicketNumber(getTagText(doc, "ETicketNumber"));

        Map<String, Object> extra = new LinkedHashMap<>();
        if (carriage != null) {
            extra.put("carNumber", carriage.replace("车", ""));
        }
        if (seat != null) {
            extra.put("seatNo", seat.replace("号", ""));
        }
        String eTicketNo = getTagText(doc, "ETicketNumber");
        if (eTicketNo != null) {
            extra.put("ticketBlackNumber", eTicketNo);
        }
        String invoiceNo = getTagText(doc, "ElectronicInvoiceRailwayETicketNumber");
        if (invoiceNo != null) {
            extra.put("ticketRedNumber", invoiceNo);
            extra.put("qrCode", invoiceNo);
        }
        extra.put("cardTip", "买票请到12306 发货请到95306,中国铁路祝您旅途愉快");
        r.setExtraData(toJson(extra));
        return r;
    }

    private TripParseResponse parseAviationXbrl(Document doc) {
        TripParseResponse r = new TripParseResponse();
        r.setTripType(TripType.FLIGHT);
        r.setDeparturePlace(getTagText(doc, "DepartureStation"));
        r.setArrivalPlace(getTagText(doc, "DestinationStation"));
        r.setCarrierName(getTagText(doc, "Carrier"));
        r.setCarrierNumber(getTagText(doc, "Flight"));
        r.setSeatClass(getTagText(doc, "Class"));
        r.setDepartureTime(parseDateTime(getTagText(doc, "CarrierDate"), getTagText(doc, "DepartureTime")));
        r.setPassengerName(getTagText(doc, "PassengerName"));
        r.setPassengerIdNo(getTagText(doc, "ValidIdNumber"));
        r.setPrice(parseBigDecimal(getTagText(doc, "TotalAmount")));
        r.setTicketNumber(getTagText(doc, "ETicketNumber"));
        r.setRemark(getTagText(doc, "Endorsement"));

        Map<String, Object> extra = new LinkedHashMap<>();
        String eTicket = getTagText(doc, "ETicketNumber");
        if (eTicket != null) {
            extra.put("barcode", eTicket);
        }
        String baggage = getTagText(doc, "FreeBaggageAllowance");
        if (baggage != null) {
            extra.put("baggageAllowance", baggage);
        }
        r.setExtraData(toJson(extra));
        return r;
    }

    private TripParseResponse attachSuggestedTemplate(TripParseResponse result) {
        if (result == null) {
            return new TripParseResponse();
        }
        if (result.getTripType() != null) {
            TicketTemplate template = templateService.resolveTemplate(null, result.getTripType());
            if (template != null) {
                result.setSuggestedTemplateId(template.getId());
            }
        }
        return result;
    }

    private static boolean hasTag(Document doc, String localName) {
        return doc.getElementsByTagNameNS("*", localName).getLength() > 0;
    }

    private static String getTagText(Document doc, String localName) {
        NodeList nodes = doc.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() > 0) {
            String text = nodes.item(0).getTextContent();
            if (text != null && !text.isBlank()) {
                return text.trim();
            }
        }
        return null;
    }

    private static String stripTrailingStation(String name) {
        if (name == null) {
            return null;
        }
        return name.endsWith("站") && name.length() > 1 ? name.substring(0, name.length() - 1) : name;
    }

    private static LocalDateTime parseDateTime(String dateStr, String timeStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(dateStr.trim().substring(0, 10));
            LocalTime time = LocalTime.MIDNIGHT;
            if (timeStr != null && !timeStr.isBlank()) {
                String cleanTime = timeStr.trim();
                if (cleanTime.length() == 5) {
                    time = LocalTime.parse(cleanTime + ":00");
                } else {
                    time = LocalTime.parse(cleanTime);
                }
            }
            return LocalDateTime.of(date, time);
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal parseBigDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.replace(",", "").replace("¥", "").replace("￥", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String toJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }
}
