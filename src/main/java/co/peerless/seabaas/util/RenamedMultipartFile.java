package co.peerless.seabaas.util;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;

/**
 * Simple MultipartFile wrapper that overrides the original filename.
 * Useful when an upstream service (e.g. DMS) uses {@link MultipartFile#getOriginalFilename()}
 * as the persisted object name.
 */
public class RenamedMultipartFile implements MultipartFile {
    private final MultipartFile delegate;
    private final String originalFilename;

    public RenamedMultipartFile(MultipartFile delegate, String originalFilename) {
        if (delegate == null) throw new IllegalArgumentException("delegate MultipartFile cannot be null");
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new IllegalArgumentException("originalFilename cannot be null/blank");
        }
        this.delegate = delegate;
        this.originalFilename = originalFilename;
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public String getOriginalFilename() {
        return originalFilename;
    }

    @Override
    public String getContentType() {
        return delegate.getContentType();
    }

    @Override
    public boolean isEmpty() {
        return delegate.isEmpty();
    }

    @Override
    public long getSize() {
        return delegate.getSize();
    }

    @Override
    public byte[] getBytes() throws IOException {
        return delegate.getBytes();
    }

    @Override
    public InputStream getInputStream() throws IOException {
        return delegate.getInputStream();
    }

    @Override
    public void transferTo(java.io.File dest) throws IOException, IllegalStateException {
        delegate.transferTo(dest);
    }
}

