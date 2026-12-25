package com.moujitx.homebox.server.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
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
import org.ofdrw.reader.OFDReader;
import org.ofdrw.reader.PageInfo;
import org.ofdrw.reader.ResourceManage;
import org.ofdrw.reader.model.AnnotionEntity;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Slf4j
public class DocumentRenderService {

    public static final int DEFAULT_MAX_AI_PAGES = 3;
    private static final int AI_MAX_DIMENSION = 2048;
    private static final float AI_JPEG_QUALITY = 0.85f;
    private static final int MIN_MEANINGFUL_TEXT_CHARS = 10;
    private static final long MAX_RAW_PASSTHROUGH_BYTES = 20L * 1024 * 1024;

    private static final Set<String> SUPPORTED_IMAGE_EXTENSIONS = Set.of(
            ".jpg", ".jpeg", ".png", ".webp", ".bmp", ".gif"
    );

    private static final Set<String> SUPPORTED_IMAGE_MIME_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/webp", "image/bmp", "image/gif"
    );

    public boolean isSupportedImage(String filename, String contentType) {
        if (contentType != null) {
            String ct = contentType.toLowerCase(Locale.ROOT).trim();
            int semi = ct.indexOf(';');
            if (semi >= 0) {
                ct = ct.substring(0, semi).trim();
            }
            if (SUPPORTED_IMAGE_MIME_TYPES.contains(ct)) {
                return true;
            }
        }
        if (filename != null) {
            String lower = filename.toLowerCase(Locale.ROOT).trim();
            for (String ext : SUPPORTED_IMAGE_EXTENSIONS) {
                if (lower.endsWith(ext)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean hasMeaningfulText(String text) {
        if (text == null) {
            return false;
        }
        return text.replaceAll("\\s+", "").length() >= MIN_MEANINGFUL_TEXT_CHARS;
    }

    /**
     * Converts raw image bytes into a resized/compressed JPEG data URI suitable for AI vision models.
     * Falls back to raw passthrough for formats ImageIO cannot decode (e.g. WebP).
     */
    public String prepareImageForAi(byte[] rawBytes, String contentType, String filename) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new IllegalArgumentException("图片文件内容为空");
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (image != null) {
                try {
                    return bufferedImageToAiDataUri(image);
                } finally {
                    image.flush();
                }
            }
        } catch (Exception e) {
            log.warn("ImageIO failed to decode image {}, attempting raw passthrough", filename, e);
        }

        String mime = resolveImageMimeType(contentType, filename);
        if (mime == null) {
            throw new IllegalArgumentException("无法解析图片文件，请确认文件未损坏且为常见图片格式（JPG/PNG/WebP）");
        }
        if (rawBytes.length > MAX_RAW_PASSTHROUGH_BYTES) {
            throw new IllegalArgumentException("该图片格式无法在服务端压缩且体积超过 20MB，请转换为 JPG 或 PNG 后重试");
        }
        return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(rawBytes);
    }

    public List<String> renderPdfPagesForAi(PDDocument document, int maxPages) {
        List<String> images = new ArrayList<>();
        int pageCount = Math.min(document.getNumberOfPages(), Math.max(1, maxPages));
        PDFRenderer renderer = new PDFRenderer(document);
        for (int i = 0; i < pageCount; i++) {
            try {
                BufferedImage img = renderer.renderImageWithDPI(i, 150, ImageType.RGB);
                try {
                    images.add(bufferedImageToAiDataUri(img));
                } finally {
                    img.flush();
                }
            } catch (Exception e) {
                log.warn("Failed to render PDF page {} for AI", i + 1, e);
            }
        }
        return images;
    }

    public List<String> renderOfdPagesForAi(OFDReader reader, int maxPages) {
        List<String> images = new ArrayList<>();
        try {
            normalizeCompositeObjects(reader);
            int totalPages = reader.getPageList() != null ? reader.getPageList().size() : 1;
            int pageCount = Math.min(Math.max(1, totalPages), Math.max(1, maxPages));
            CanvasImageMaker maker = new CompositeFixedCanvasImageMaker(reader, 6);
            for (int i = 0; i < pageCount; i++) {
                try {
                    BufferedImage img = maker.makePage(i);
                    if (img != null) {
                        try {
                            images.add(bufferedImageToAiDataUri(img));
                        } finally {
                            img.flush();
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to render OFD page {} for AI", i + 1, e);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to render OFD pages for AI", e);
        }
        return images;
    }

    public String renderPdfPreview(PDDocument document) {
        try {
            PDFRenderer renderer = new PDFRenderer(document);
            BufferedImage image = renderer.renderImageWithDPI(0, 150, ImageType.RGB);
            try {
                return imageToPngBase64(image);
            } finally {
                image.flush();
            }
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

    public String renderOfdPreview(OFDReader reader) {
        try {
            normalizeCompositeObjects(reader);
            CanvasImageMaker maker = new CompositeFixedCanvasImageMaker(reader, 6);
            BufferedImage image = maker.makePage(0);
            try {
                return imageToPngBase64(image);
            } finally {
                image.flush();
            }
        } catch (Exception e) {
            log.warn("Failed to render OFD preview image", e);
            return null;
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

    private String bufferedImageToAiDataUri(BufferedImage source) throws IOException {
        int srcW = source.getWidth();
        int srcH = source.getHeight();
        int targetW = srcW;
        int targetH = srcH;
        if (srcW > AI_MAX_DIMENSION || srcH > AI_MAX_DIMENSION) {
            double scale = Math.min((double) AI_MAX_DIMENSION / srcW, (double) AI_MAX_DIMENSION / srcH);
            targetW = Math.max(1, (int) Math.round(srcW * scale));
            targetH = Math.max(1, (int) Math.round(srcH * scale));
        }

        BufferedImage rgb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, targetW, targetH);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, targetW, targetH, null);
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
            if (writers.hasNext()) {
                ImageWriter writer = writers.next();
                try (MemoryCacheImageOutputStream ios = new MemoryCacheImageOutputStream(baos)) {
                    writer.setOutput(ios);
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    if (param.canWriteCompressed()) {
                        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        param.setCompressionQuality(AI_JPEG_QUALITY);
                    }
                    writer.write(null, new IIOImage(rgb, null, null), param);
                } finally {
                    writer.dispose();
                }
            } else {
                ImageIO.write(rgb, "jpg", baos);
            }
            return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
        } finally {
            rgb.flush();
        }
    }

    private String imageToPngBase64(BufferedImage image) {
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

    private String resolveImageMimeType(String contentType, String filename) {
        if (contentType != null) {
            String ct = contentType.toLowerCase(Locale.ROOT).trim();
            int semi = ct.indexOf(';');
            if (semi >= 0) {
                ct = ct.substring(0, semi).trim();
            }
            if (SUPPORTED_IMAGE_MIME_TYPES.contains(ct)) {
                return "image/jpg".equals(ct) ? "image/jpeg" : ct;
            }
        }
        if (filename != null) {
            String lower = filename.toLowerCase(Locale.ROOT).trim();
            if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
            if (lower.endsWith(".png")) return "image/png";
            if (lower.endsWith(".webp")) return "image/webp";
            if (lower.endsWith(".bmp")) return "image/bmp";
            if (lower.endsWith(".gif")) return "image/gif";
        }
        return null;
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
}
