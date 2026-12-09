package com.careerpilot.profile;

import com.careerpilot.common.InvalidFileException;
import com.careerpilot.common.ResourceNotFoundException;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Profil fotoğrafı: yalnızca JPEG/PNG (içerik imzasıyla doğrulanır, istemcinin Content-Type'ına
 * güvenilmez), en fazla 2 MB. Dosya adı UUID'dir; yalnızca kimliği doğrulanmış endpoint üzerinden
 * servis edilir (statik/public yol yok). Ayrı bir storage servisi eklenmedi: CV'lerle aynı kalıcı
 * volume'un alt dizini kullanılır.
 */
@Service
public class ProfilePhotoService {

    public static final long MAX_BYTES = 2L * 1024 * 1024;
    private static final Logger log = LoggerFactory.getLogger(ProfilePhotoService.class);

    public record Photo(byte[] content, String contentType) {}

    private final Path root;
    private final ProfileService profileService;

    public ProfilePhotoService(@Value("${app.storage.photo-directory}") String directory, ProfileService profileService) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        this.profileService = profileService;
    }

    @PostConstruct
    void ensureDirectory() throws IOException {
        Files.createDirectories(root);
    }

    @Transactional
    public void upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Choose an image file to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidFileException("The photo must be 2 MB or smaller");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidFileException("The photo could not be read");
        }
        String contentType = detectType(bytes);
        if (contentType == null) {
            throw new InvalidFileException("Only JPEG and PNG photos are supported");
        }
        String key = UUID.randomUUID() + (contentType.equals("image/png") ? ".png" : ".jpg");
        try {
            Files.write(root.resolve(key), bytes);
        } catch (IOException ex) {
            log.error("Could not write profile photo", ex);
            throw new InvalidFileException("Could not save the photo");
        }
        UserProfile profile = profileService.getOrCreateProfile();
        String previous = profile.getPhotoStorageKey();
        profile.setPhotoStorageKey(key);
        profile.setPhotoContentType(contentType);
        deleteQuietly(previous);
    }

    @Transactional(readOnly = true)
    public Photo get() {
        UserProfile profile = profileService.getOrCreateProfile();
        return read(profile).orElseThrow(() -> new ResourceNotFoundException("No profile photo"));
    }

    @Transactional
    public void remove() {
        UserProfile profile = profileService.getOrCreateProfile();
        String previous = profile.getPhotoStorageKey();
        profile.setPhotoStorageKey(null);
        profile.setPhotoContentType(null);
        deleteQuietly(previous);
    }

    java.util.Optional<Photo> read(UserProfile profile) {
        if (profile.getPhotoStorageKey() == null) {
            return java.util.Optional.empty();
        }
        Path target = root.resolve(profile.getPhotoStorageKey()).normalize();
        if (!target.startsWith(root)) {
            return java.util.Optional.empty();
        }
        try {
            return java.util.Optional.of(new Photo(Files.readAllBytes(target), profile.getPhotoContentType()));
        } catch (IOException ex) {
            return java.util.Optional.empty();
        }
    }

    private void deleteQuietly(String key) {
        if (key == null) {
            return;
        }
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException ex) {
            log.warn("Could not delete old profile photo");
        }
    }

    static String detectType(byte[] b) {
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        return null;
    }
}
