package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

/**
 * Stores one square profile photo per user, re-encoded to JPEG (which also
 * strips EXIF data). Each upload gets a new file name so caches pick it up;
 * the previous file is deleted by the caller once the row is updated.
 */
@Service
@Slf4j
public class AvatarStorageService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int SIZE = 512;
    private static final float JPEG_QUALITY = 0.85f;

    private final Path root;

    public AvatarStorageService(
            @Value("${duka.uploads.avatars-dir:uploads/avatars}") String avatarsDir) {
        this.root = Paths.get(avatarsDir).toAbsolutePath().normalize();
    }

    /** Saves the photo and returns the relative path stored on the user row. */
    public String store(Long tenantId, Long userId, MultipartFile file) {
        byte[] jpeg = process(file);
        String relativePath = tenantId + "/" + userId + "/avatar-" + UUID.randomUUID() + ".jpg";
        Path target = resolve(relativePath);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, jpeg);
        } catch (IOException e) {
            throw new BadRequestException("Could not save the profile photo");
        }
        return relativePath;
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(relativePath));
        } catch (IOException e) {
            log.warn("Could not delete profile photo {}: {}", relativePath, e.getMessage());
        }
    }

    public String publicUrl(Long tenantId, Long userId, String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return null;
        }
        return ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/avatars/")
                .path(relativePath)
                .toUriString();
    }

    /** Resolves a stored file for public serving; anything outside the upload root is rejected. */
    public Path resolveForServing(Long tenantId, Long userId, String fileName) {
        if (fileName == null || !fileName.matches("avatar-[A-Za-z0-9-]+\\.jpg")) {
            throw new ResourceNotFoundException("Photo", "file", fileName);
        }
        Path file = root.resolve(tenantId.toString())
                .resolve(userId.toString())
                .resolve(fileName)
                .normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Photo", "file", fileName);
        }
        return file;
    }

    private byte[] process(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a photo to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Photo must be 5 MB or smaller");
        }

        BufferedImage decoded;
        try (InputStream input = file.getInputStream()) {
            decoded = Thumbnails.of(input).useExifOrientation(true).scale(1.0).asBufferedImage();
        } catch (Exception e) {
            throw new BadRequestException("That file is not a readable image");
        }
        if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
            throw new BadRequestException("That file is not a readable image");
        }

        try {
            BufferedImage scaled = decoded;
            if (Math.max(decoded.getWidth(), decoded.getHeight()) > SIZE) {
                scaled = Thumbnails.of(decoded).size(SIZE, SIZE).asBufferedImage();
            }
            return encodeJpeg(scaled);
        } catch (IOException e) {
            throw new BadRequestException("Could not process this photo");
        }
    }

    private static byte[] encodeJpeg(BufferedImage image) throws IOException {
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(output)) {
            writer.setOutput(stream);
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(rgb, null, null), params);
        } finally {
            writer.dispose();
        }
        return output.toByteArray();
    }

    private Path resolve(String relativePath) {
        return root.resolve(relativePath).normalize();
    }
}
