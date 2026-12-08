package com.careerpilot.profile;

import com.careerpilot.common.InvalidFileException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * CV PDF dosyalarının kalıcı, korumalı diskte depolanması. Fiziksel dosya adları UUID
 * tabanlıdır (kullanıcının orijinal dosya adıyla hiçbir ilişkisi yoktur) — path traversal
 * riski yapısal olarak ortadan kalkar. Dosyalara yalnızca kimliği doğrulanmış istekler
 * üzerinden, {@code ResumeController} aracılığıyla erişilir; hiçbir zaman statik/public
 * bir yoldan servis edilmez.
 */
@Service
public class ResumeStorageService {

    private static final Logger log = LoggerFactory.getLogger(ResumeStorageService.class);

    private final Path rootDirectory;

    public ResumeStorageService(@Value("${app.storage.resume-directory}") String resumeDirectory) {
        this.rootDirectory = Path.of(resumeDirectory).toAbsolutePath().normalize();
    }

    @PostConstruct
    void ensureDirectoryExists() throws IOException {
        Files.createDirectories(rootDirectory);
        log.info("Resume storage directory ready: {}", rootDirectory);
    }

    public String store(InputStream content) {
        String storageKey = UUID.randomUUID() + ".pdf";
        Path target = rootDirectory.resolve(storageKey);
        try {
            Files.copy(content, target);
        } catch (IOException ex) {
            log.error("Could not write resume file to {}", target, ex);
            throw new InvalidFileException("Could not save the uploaded file");
        }
        return storageKey;
    }

    public byte[] read(String storageKey) {
        Path target = resolveSafely(storageKey);
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new InvalidFileException("Stored file could not be read");
        }
    }

    public void delete(String storageKey) {
        if (storageKey == null) {
            return;
        }
        Path target = resolveSafely(storageKey);
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Could not delete stored resume file: {}", storageKey);
        }
    }

    private Path resolveSafely(String storageKey) {
        Path target = rootDirectory.resolve(storageKey).normalize();
        if (!target.startsWith(rootDirectory)) {
            throw new InvalidFileException("Invalid file reference");
        }
        return target;
    }
}
