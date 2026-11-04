package com.cityissues.report.photo;

import com.cityissues.report.web.Errors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;

/** Stores photos on disk (a Docker volume in compose). The DB keeps only the file name. */
@Component
public class PhotoStorage {

    private final Path dir;

    public PhotoStorage(@Value("${app.photos-dir}") Path dir) throws IOException {
        this.dir = Files.createDirectories(dir.toAbsolutePath());
    }

    /** Checks the real file content (not the client's header) and saves it. Returns the stored file name. */
    public String save(MultipartFile file) {
        try {
            byte[] head;
            try (InputStream in = file.getInputStream()) {
                head = in.readNBytes(12);
            }
            String extension = detectExtension(head);
            if (extension == null) {
                throw Errors.badRequest("Photo must be a JPEG, PNG or WebP image");
            }
            String name = UUID.randomUUID() + "." + extension;
            file.transferTo(dir.resolve(name));
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store photo", e);
        }
    }

    /** Same checks for bytes the app already has (the bundled seed photos). */
    public String save(byte[] data) {
        String extension = detectExtension(java.util.Arrays.copyOf(data, Math.min(12, data.length)));
        if (extension == null) {
            throw new IllegalArgumentException("Seed photo is not a JPEG, PNG or WebP image");
        }
        String name = UUID.randomUUID() + "." + extension;
        try {
            Files.write(dir.resolve(name), data);
            return name;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store photo", e);
        }
    }

    /** Best effort: a missing file is not an error. */
    public void delete(String name) {
        try {
            Files.deleteIfExists(dir.resolve(name).normalize());
        } catch (IOException e) {
            org.slf4j.LoggerFactory.getLogger(PhotoStorage.class).warn("Could not delete photo {}: {}", name, e.getMessage());
        }
    }

    public Resource load(String name) {
        return new FileSystemResource(dir.resolve(name));
    }

    public static MediaType mediaType(String name) {
        if (name.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (name.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }

    private static String detectExtension(byte[] h) {
        if (h.length >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (h.length >= 8 && Arrays.equals(Arrays.copyOf(h, 8),
                new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})) {
            return "png";
        }
        if (h.length >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') {
            return "webp";
        }
        return null;
    }
}
