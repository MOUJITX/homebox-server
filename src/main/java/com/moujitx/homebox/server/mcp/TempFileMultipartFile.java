package com.moujitx.homebox.server.mcp;

import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Temp-file-backed MultipartFile so URL/Base64 uploads stream to disk
 * instead of retaining large buffers in the 256MB JVM heap.
 */
public class TempFileMultipartFile implements MultipartFile, AutoCloseable {

    private final Path tempFile;
    private final String originalFilename;
    private final String contentType;
    private final long size;

    public TempFileMultipartFile(Path tempFile, String originalFilename, String contentType) throws IOException {
        this.tempFile = tempFile;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.size = Files.size(tempFile);
    }

    @Override
    public String getName() {
        return "file";
    }

    @Override
    public String getOriginalFilename() {
        return originalFilename;
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public boolean isEmpty() {
        return size == 0;
    }

    @Override
    public long getSize() {
        return size;
    }

    @Override
    public byte[] getBytes() throws IOException {
        return Files.readAllBytes(tempFile);
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return Files.newInputStream(tempFile);
    }

    @Override
    public void transferTo(File dest) throws IOException {
        Files.copy(tempFile, dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override
    public void close() {
        try {
            Files.deleteIfExists(tempFile);
        } catch (IOException ignored) {
            // best-effort cleanup
        }
    }
}
