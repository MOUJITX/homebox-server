package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.InvoiceParseResponse;
import com.moujitx.homebox.server.enums.InvoiceType;
import com.moujitx.homebox.server.exception.AiRecognitionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.ofdrw.reader.ContentExtractor;
import org.ofdrw.reader.OFDReader;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceParseService {

    private final AiService aiService;
    private final DocumentRenderService documentRenderService;

    public boolean isSupportedInvoiceFile(String filename, String contentType) {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        return lower.endsWith(".xml")
                || lower.endsWith(".pdf")
                || lower.endsWith(".ofd")
                || documentRenderService.isSupportedImage(filename, contentType);
    }

    public InvoiceParseResponse parse(byte[] fileContent, String filename) {
        return parse(fileContent, filename, null);
    }

    public InvoiceParseResponse parse(byte[] fileContent, String filename, String contentType) {
        String lower = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        if (lower.endsWith(".xml")) {
            return parseXml(fileContent);
        } else if (lower.endsWith(".pdf")) {
            return parsePdf(fileContent);
        } else if (lower.endsWith(".ofd")) {
            return parseOfd(fileContent);
        } else if (documentRenderService.isSupportedImage(filename, contentType)) {
            return parseImage(fileContent, contentType, filename);
        }
        throw new IllegalArgumentException("不支持的发票文件格式：" + filename + "（仅支持 PDF、OFD、XML 或常见图片格式）");
    }

    private InvoiceParseResponse parseImage(byte[] content, String contentType, String filename) {
        try {
            String dataUri = documentRenderService.prepareImageForAi(content, contentType, filename);
            // Image invoices use the original image directly for preview (previewImage remains null)
            return aiService.extractInvoiceInfoFromImages(List.of(dataUri));
        } catch (AiRecognitionException e) {
            log.warn("AI image invoice extraction failed: {}", e.getMessage());
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("Image invoice parsing failed", e);
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setParseError("图片发票解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private InvoiceParseResponse parseXml(byte[] content) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new ByteArrayInputStream(content)));
            doc.getDocumentElement().normalize();

            InvoiceParseResponse result = new InvoiceParseResponse();
            Element root = doc.getDocumentElement();

            // TaxSupervisionInfo: invoice number and date
            Element taxInfo = getChildElement(root, "TaxSupervisionInfo");
            if (taxInfo != null) {
                result.setInvoiceNumber(getElementText(taxInfo, "InvoiceNumber"));
                String dateStr = getElementText(taxInfo, "IssueTime");
                if (dateStr != null && !dateStr.isEmpty()) {
                    try {
                        result.setInvoiceDate(LocalDate.parse(dateStr.substring(0, 10)));
                    } catch (Exception ignored) {
                    }
                }
            }

            // EInvoiceData: seller, buyer, amounts, remark
            Element data = getChildElement(root, "EInvoiceData");
            if (data != null) {
                // Seller info
                Element seller = getChildElement(data, "SellerInformation");
                if (seller != null) {
                    result.setSellerName(getElementText(seller, "SellerName"));
                    result.setSellerTaxId(getElementText(seller, "SellerIdNum"));
                }

                // Buyer info
                Element buyer = getChildElement(data, "BuyerInformation");
                if (buyer != null) {
                    result.setBuyerName(getElementText(buyer, "BuyerName"));
                    result.setBuyerTaxId(getElementText(buyer, "BuyerIdNum"));
                }

                // Amounts
                Element basic = getChildElement(data, "BasicInformation");
                if (basic != null) {
                    result.setAmount(parseBigDecimal(getElementText(basic, "TotalAmWithoutTax")));
                    result.setTaxAmount(parseBigDecimal(getElementText(basic, "TotalTaxAm")));
                    result.setTotalAmount(parseBigDecimal(getElementText(basic, "TotalTax-includedAmount")));
                }

                // Remark
                Element additional = getChildElement(data, "AdditionalInformation");
                if (additional != null) {
                    result.setRemark(getElementText(additional, "Remark"));
                }
            }

            // Invoice type from Header/InherentLabel/EInvoiceType
            Element header = getChildElement(root, "Header");
            if (header != null) {
                Element inherent = getChildElement(header, "InherentLabel");
                if (inherent != null) {
                    Element eInvoiceType = getChildElement(inherent, "EInvoiceType");
                    Element generalOrSpecialVAT = getChildElement(inherent, "GeneralOrSpecialVAT");
                    if (eInvoiceType != null) {
                        result.setInvoiceType(
                                mapInvoiceType(
                                        getElementText(eInvoiceType, "LabelCode"),
                                        getElementText(generalOrSpecialVAT, "LabelCode")));
                    }
                    Element issuType = getChildElement(inherent, "InIssuType");
                    if (issuType != null) {
                        result.setInvoiceStatus("Y".equals(getElementText(issuType, "LabelCode"))
                                ? com.moujitx.homebox.server.enums.InvoiceStatus.NORMAL
                                : com.moujitx.homebox.server.enums.InvoiceStatus.RED_FLUSHED);
                    }
                }
            }

            if (result.getInvoiceType() == null) {
                result.setInvoiceType(InvoiceType.DIGITAL_INVOICE);
            }
            if (result.getInvoiceStatus() == null) {
                result.setInvoiceStatus(com.moujitx.homebox.server.enums.InvoiceStatus.NORMAL);
            }

            return result;
        } catch (Exception e) {
            log.warn("XML parsing failed", e);
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setParseError("XML 发票文件解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private InvoiceParseResponse parsePdf(byte[] content) {
        String previewImage = null;
        try (PDDocument document = Loader.loadPDF(content)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            previewImage = documentRenderService.renderPdfPreview(document);

            log.debug("Extracted PDF text:\n{}", text);
            InvoiceParseResponse result;
            if (documentRenderService.hasMeaningfulText(text)) {
                result = aiService.extractInvoiceInfo(text);
            } else {
                log.info("PDF has no extractable text, falling back to image-based AI recognition");
                List<String> pageImages = documentRenderService.renderPdfPagesForAi(
                        document, DocumentRenderService.DEFAULT_MAX_AI_PAGES);
                if (pageImages.isEmpty()) {
                    result = new InvoiceParseResponse();
                    result.setParseError("PDF 无法提取文本且渲染图片失败");
                } else {
                    result = aiService.extractInvoiceInfoFromImages(pageImages);
                }
            }
            result.setPreviewImage(previewImage);
            return result;
        } catch (AiRecognitionException e) {
            log.warn("AI PDF invoice extraction failed: {}", e.getMessage());
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setPreviewImage(previewImage);
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("PDF parsing failed", e);
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setPreviewImage(previewImage);
            fallback.setParseError("PDF 发票文件解析失败：" + e.getMessage());
            return fallback;
        }
    }

    private InvoiceParseResponse parseOfd(byte[] content) {
        String previewImage = null;
        try (OFDReader reader = new OFDReader(new ByteArrayInputStream(content))) {
            ContentExtractor extractor = new ContentExtractor(reader);
            List<String> textList = extractor.extractAll();
            String text = String.join("\n", textList);
            log.debug("Extracted OFD text content:\n{}", text);

            previewImage = documentRenderService.renderOfdPreview(reader);

            InvoiceParseResponse result;
            if (documentRenderService.hasMeaningfulText(text)) {
                result = aiService.extractInvoiceInfo(text);
            } else {
                log.info("OFD has no extractable text, falling back to image-based AI recognition");
                List<String> pageImages = documentRenderService.renderOfdPagesForAi(
                        reader, DocumentRenderService.DEFAULT_MAX_AI_PAGES);
                if (pageImages.isEmpty()) {
                    result = new InvoiceParseResponse();
                    result.setParseError("OFD 无法提取文本且渲染图片失败");
                } else {
                    result = aiService.extractInvoiceInfoFromImages(pageImages);
                }
            }
            result.setPreviewImage(previewImage);
            return result;
        } catch (AiRecognitionException e) {
            log.warn("AI OFD invoice extraction failed: {}", e.getMessage());
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setPreviewImage(previewImage);
            fallback.setParseError(e.getMessage());
            return fallback;
        } catch (Exception e) {
            log.warn("OFD parsing failed", e);
            InvoiceParseResponse fallback = new InvoiceParseResponse();
            fallback.setPreviewImage(previewImage);
            fallback.setParseError("OFD 发票文件解析失败：" + e.getMessage());
            return fallback;
        }
    }

    public String renderPdfPreview(byte[] content) {
        return documentRenderService.renderPdfPreview(content);
    }

    public String renderOfdPreview(byte[] content) {
        return documentRenderService.renderOfdPreview(content);
    }

    private InvoiceType mapInvoiceType(String eInvoiceType, String generalOrSpecialVAT) {
        if ("01".equals(eInvoiceType)) {
            return switch (generalOrSpecialVAT != null ? generalOrSpecialVAT : "") {
                case "02" -> InvoiceType.DIGITAL_INVOICE;
                default -> InvoiceType.OTHER;
            };
        }

        return InvoiceType.OTHER;
    }

    private String getElementText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() > 0) {
            String text = nodes.item(0).getTextContent();
            return (text != null && !text.isBlank()) ? text.trim() : null;
        }
        return null;
    }

    private Element getChildElement(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() > 0 && nodes.item(0) instanceof Element) {
            return (Element) nodes.item(0);
        }
        return null;
    }

    private BigDecimal parseBigDecimal(String value) {
        if (value == null || value.isBlank())
            return null;
        try {
            return new BigDecimal(value.replace(",", "").replace("¥", "").replace("￥", "").trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
