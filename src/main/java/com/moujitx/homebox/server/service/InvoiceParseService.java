package com.moujitx.homebox.server.service;

import com.moujitx.homebox.server.dto.response.InvoiceParseResponse;
import com.moujitx.homebox.server.enums.InvoiceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.ofdrw.converter.AWTMaker;
import org.ofdrw.converter.canvas.CanvasImageMaker;
import org.ofdrw.core.annotation.pageannot.Annot;
import org.ofdrw.core.basicStructure.pageObj.layer.CT_Layer;
import org.ofdrw.core.basicStructure.pageObj.layer.PageBlockType;
import org.ofdrw.core.basicStructure.pageObj.layer.block.CT_PageBlock;
import org.ofdrw.core.basicStructure.pageObj.layer.block.CompositeObject;
import org.ofdrw.core.basicType.ST_Array;
import org.ofdrw.core.basicType.ST_Box;
import org.ofdrw.core.compositeObj.CT_VectorG;
import org.ofdrw.reader.ContentExtractor;
import org.ofdrw.reader.OFDReader;
import org.ofdrw.reader.PageInfo;
import org.ofdrw.reader.ResourceManage;
import org.ofdrw.reader.model.AnnotionEntity;

@Service
@RequiredArgsConstructor
@Slf4j
public class InvoiceParseService {

    private final AiService aiService;

    public InvoiceParseResponse parse(byte[] fileContent, String filename) {
        String lower = filename != null ? filename.toLowerCase() : "";
        if (lower.endsWith(".xml")) {
            return parseXml(fileContent);
        } else if (lower.endsWith(".pdf")) {
            return parsePdf(fileContent);
        } else if (lower.endsWith(".ofd")) {
            return parseOfd(fileContent);
        }
        throw new IllegalArgumentException("Unsupported file format: " + filename);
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
            log.warn("XML parsing failed, returning empty result", e);
            return new InvoiceParseResponse();
        }
    }

    private InvoiceParseResponse parsePdf(byte[] content) {
        try {
            PDDocument document = Loader.loadPDF(content);
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);

            String previewImage = renderPdfPreview(document);
            document.close();

            log.debug("Extracted PDF text:\n{}", text);
            InvoiceParseResponse result = aiService.extractInvoiceInfo(text);
            result.setPreviewImage(previewImage);
            return result;
        } catch (Exception e) {
            log.warn("PDF parsing failed, returning empty result", e);
            return new InvoiceParseResponse();
        }
    }

    private InvoiceParseResponse parseOfd(byte[] content) {
        try (OFDReader reader = new OFDReader(new ByteArrayInputStream(content))) {
            ContentExtractor extractor = new ContentExtractor(reader);
            List<String> textList = extractor.extractAll();
            String text = String.join("\n", textList);
            log.debug("Extracted OFD text content:\n{}", text);

            String previewImage = renderOfdPreview(reader);

            InvoiceParseResponse result = aiService.extractInvoiceInfo(text);
            result.setPreviewImage(previewImage);
            return result;
        } catch (Exception e) {
            log.warn("OFD parsing failed, returning empty result", e);
            return new InvoiceParseResponse();
        }
    }

    private String renderPdfPreview(PDDocument document) {
        try {
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, 150, ImageType.RGB);
            String base64 = imageToBase64(image);
            image.flush();
            return base64;
        } catch (Exception e) {
            log.warn("Failed to render PDF preview image", e);
            return null;
        }
    }

    public String renderPdfPreview(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            return renderPdfPreview(document);
        } catch (Exception e) {
            log.warn("Failed to render PDF preview from bytes", e);
            return null;
        }
    }

    private String renderOfdPreview(OFDReader reader) {
        try {
            normalizeCompositeObjects(reader);
            CanvasImageMaker maker = new CompositeFixedCanvasImageMaker(reader, 6);
            BufferedImage image = maker.makePage(0);
            String base64 = imageToBase64(image);
            image.flush();
            return base64;
        } catch (Exception e) {
            log.warn("Failed to render OFD preview image", e);
            return null;
        }
    }

    /**
     * Workaround for ofdrw 2.5.3 {@code AWTMaker.writeComposite}, which reads a
     * {@link CompositeObject}'s {@code Boundary} but never translates the child content by
     * {@code (TopLeftX, TopLeftY)}. Folding the boundary origin into {@code CTM} restores the
     * OFD-specified placement without mutating the source file on disk.
     */
    private static void normalizeCompositeObjects(OFDReader reader) {
        Set<org.dom4j.Element> visited = Collections.newSetFromMap(new IdentityHashMap<>());

        List<PageInfo> pages = reader.getPageList();
        if (pages != null) {
            for (PageInfo pageInfo : pages) {
                if (pageInfo == null) {
                    continue;
                }
                for (CT_Layer layer : pageInfo.getAllLayer()) {
                    normalizeCompositeBlock(layer, visited);
                }
            }
        }

        ResourceManage resMgt = reader.getResMgt();
        if (resMgt != null) {
            List<CT_VectorG> vectorGs = resMgt.getCompositeGraphicUnits();
            if (vectorGs != null) {
                for (CT_VectorG vectorG : vectorGs) {
                    if (vectorG != null) {
                        normalizeCompositeBlock(vectorG.getContent(), visited);
                    }
                }
            }
        }

        List<AnnotionEntity> annotations = reader.getAnnotationEntities();
        if (annotations != null) {
            for (AnnotionEntity entity : annotations) {
                if (entity == null || entity.getAnnots() == null) {
                    continue;
                }
                for (Annot annot : entity.getAnnots()) {
                    if (annot != null) {
                        normalizeCompositeBlock(annot.getAppearance(), visited);
                    }
                }
            }
        }
    }

    private static void normalizeCompositeBlock(CT_PageBlock block, Set<org.dom4j.Element> visited) {
        if (block == null || !visited.add(block.getProxy())) {
            return;
        }
        List<PageBlockType> units = block.getPageBlocks();
        if (units == null) {
            return;
        }
        for (PageBlockType unit : units) {
            if (unit instanceof CompositeObject comp) {
                applyCompositeBoundaryToCtm(comp, visited);
            } else if (unit instanceof CT_PageBlock childBlock) {
                normalizeCompositeBlock(childBlock, visited);
            }
        }
    }

    private static void applyCompositeBoundaryToCtm(CompositeObject comp, Set<org.dom4j.Element> visited) {
        if (!visited.add(comp.getProxy())) {
            return;
        }
        ST_Box boundary = comp.getBoundary();
        if (boundary == null) {
            return;
        }
        double bx = boundary.getTopLeftX() != null ? boundary.getTopLeftX() : 0.0;
        double by = boundary.getTopLeftY() != null ? boundary.getTopLeftY() : 0.0;
        if (bx == 0.0 && by == 0.0) {
            return;
        }
        ST_Array ctm = comp.getCTM();
        if (ctm == null) {
            comp.setCTM(new ST_Array(1, 0, 0, 1, bx, by));
            return;
        }
        Double[] v = ctm.toDouble();
        if (v != null && v.length >= 6) {
            comp.setCTM(new ST_Array(v[0], v[1], v[2], v[3], v[4] + bx, v[5] + by));
        }
    }

    private static final class CompositeFixedCanvasImageMaker extends CanvasImageMaker {

        private CompositeFixedCanvasImageMaker(OFDReader reader, double ppm) {
            super(reader, ppm);
        }

        @Override
        protected AWTMaker createStampMaker(OFDReader stampReader, double ppm) {
            normalizeCompositeObjects(stampReader);
            return new CompositeFixedCanvasImageMaker(stampReader, ppm);
        }
    }

    public String renderOfdPreview(byte[] content) {
        try (OFDReader reader = new OFDReader(new ByteArrayInputStream(content))) {
            return renderOfdPreview(reader);
        } catch (Exception e) {
            log.warn("Failed to render OFD preview from bytes", e);
            return null;
        }
    }

    private String imageToBase64(BufferedImage image) {
        BufferedImage opaque = image;
        if (image.getColorModel().hasAlpha()) {
            opaque = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = opaque.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, opaque.getWidth(), opaque.getHeight());
                g.drawImage(image, 0, 0, null);
            } finally {
                g.dispose();
            }
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(opaque, "png", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException e) {
            log.warn("Failed to convert image to base64", e);
            return null;
        } finally {
            if (opaque != image) {
                opaque.flush();
            }
        }
    }

    private InvoiceType mapInvoiceType(String eInvoiceType, String generalOrSpecialVAT) {
        if (eInvoiceType.equals("01")) {
            return switch (generalOrSpecialVAT) {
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
