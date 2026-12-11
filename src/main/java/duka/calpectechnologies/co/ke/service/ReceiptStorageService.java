package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Stores supplier receipts (PDF or photo) on local disk, one folder per tenant.
 */
@Service
public class ReceiptStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg", "webp");
    private static final long MAX_BYTES = 10L * 1024 * 1024;

    private final Path root;

    public ReceiptStorageService(@Value("${duka.uploads.receipts-dir:uploads/receipts}") String receiptsDir) {
        this.root = Paths.get(receiptsDir).toAbsolutePath().normalize();
    }

    /** Saves the upload and returns the tenant-scoped receipt path stored on the batch. */
    public String store(MultipartFile file, Long tenantId) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Receipt file is required");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Receipt must be 10 MB or smaller");
        }
        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Receipt must be a PDF or an image");
        }

        String fileName = UUID.randomUUID() + "." + extension;
        Path tenantDir = tenantDir(tenantId);
        try {
            Files.createDirectories(tenantDir);
            file.transferTo(tenantDir.resolve(fileName));
        } catch (IOException e) {
            throw new BadRequestException("Failed to save receipt");
        }
        return tenantId + "/" + fileName;
    }

    public boolean exists(String receiptPath, Long tenantId) {
        String fileName = fileNameFrom(receiptPath, tenantId);
        return fileName != null && Files.isRegularFile(tenantDir(tenantId).resolve(fileName));
    }

    /** Resolves a stored file name for the current tenant; rejects anything outside its folder. */
    public Path load(String fileName, Long tenantId) {
        if (fileName == null || fileName.isBlank()
                || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            throw new ResourceNotFoundException("Receipt", "file", fileName);
        }
        Path file = tenantDir(tenantId).resolve(fileName).normalize();
        if (!file.startsWith(tenantDir(tenantId)) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Receipt", "file", fileName);
        }
        return file;
    }

    private String fileNameFrom(String receiptPath, Long tenantId) {
        if (receiptPath == null) return null;
        String prefix = tenantId + "/";
        if (!receiptPath.startsWith(prefix)) return null;
        String fileName = receiptPath.substring(prefix.length());
        return fileName.isBlank() || fileName.contains("..") || fileName.contains("/") ? null : fileName;
    }

    private Path tenantDir(Long tenantId) {
        return root.resolve(String.valueOf(tenantId)).normalize();
    }

    private static String extensionOf(String fileName) {
        if (fileName == null) return "";
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
