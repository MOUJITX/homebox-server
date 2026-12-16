package com.moujitx.homebox.server.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.ofdrw.converter.FontLoader;
import org.ofdrw.converter.font.TrueTypeFont;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Installs the bundled CJK font as default fallback for ofdrw.
 *
 * <p>Many Chinese OFD invoices reference system fonts such as SimSun, SimHei, KaiTi, or DengXian
 * without embedding them. On a host without CJK fonts (such as the Alpine based Docker image),
 * {@link FontLoader} falls back to a Latin-only default font and renders all CJK characters as
 * missing-glyph boxes.
 *
 * <p>When {@link FontLoader} has no CJK-capable default font, this configuration extracts the
 * bundled WenQuanYi Micro Hei font and loads it as ofdrw's default font. Hosts that already
 * provide the referenced system fonts or a CJK-capable default font are left untouched.
 */
@Configuration
@Slf4j
public class OfdFontConfig {

    private static final String FALLBACK_FONT_RESOURCE = "/fonts/wqy-microhei.ttc";

    private static boolean installed;

    @PostConstruct
    synchronized void installCjkFallbackFont() {
        if (installed) {
            return;
        }
        try {
            FontLoader fontLoader = FontLoader.getInstance();
            TrueTypeFont currentDefault = fontLoader.getDefaultFont();
            if (currentDefault != null && FontLoader.supportsChinese(currentDefault)) {
                installed = true;
                log.debug("ofdrw already has a CJK-capable default font '{}'", currentDefault.psName);
                return;
            }

            Path tempFont = extractBundledFont();
            if (FontLoader.loadAsDefaultFont(tempFont.toAbsolutePath().toString())) {
                installed = true;
                TrueTypeFont loaded = fontLoader.getDefaultFont();
                log.info("Installed CJK fallback font '{}' for ofdrw",
                        loaded != null ? loaded.psName : FALLBACK_FONT_RESOURCE);
            } else {
                log.warn("Could not load bundled CJK fallback font '{}' for ofdrw", FALLBACK_FONT_RESOURCE);
            }
        } catch (Exception e) {
            // Not fatal: ofdrw keeps its default substitution, only CJK text of non-embedded
            // fonts may be missing when the host has no CJK fonts.
            log.warn("Could not install the bundled CJK fallback font for ofdrw, OFD previews may miss CJK text", e);
        }
    }

    private static Path extractBundledFont() throws IOException {
        try (InputStream in = OfdFontConfig.class.getResourceAsStream(FALLBACK_FONT_RESOURCE)) {
            if (in == null) {
                throw new IOException("Font resource not found: " + FALLBACK_FONT_RESOURCE);
            }
            Path tempFont = Files.createTempFile("homebox-ofd-cjk-font-", ".ttc");
            tempFont.toFile().deleteOnExit();
            Files.copy(in, tempFont, StandardCopyOption.REPLACE_EXISTING);
            return tempFont;
        }
    }
}
