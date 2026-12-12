package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ProductImageResponse;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.ProductImage;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.ProductImageRepository;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Product photo pipeline. Photos are re-encoded (which also strips EXIF/GPS data and
 * fixes phone rotation) into a 1000 px main image and a 300 px thumbnail stored on
 * disk per tenant/product. Each product keeps at most three photos; a fourth upload
 * replaces the oldest photo that is not the primary one, and the primary photo is
 * never replaced automatically.
 */
@Service
@Slf4j
public class ProductImageService {

    private static final int MAX_IMAGES = 3;
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAIN_SIZE = 1000;
    private static final int THUMB_SIZE = 300;
    private static final float JPEG_QUALITY = 0.8f;

    private final Path root;
    private final ProductImageRepository imageRepository;
    private final ProductRepository productRepository;
    private final AuditLogService auditLogService;
    private final MediaUrlService mediaUrlService;

    public ProductImageService(ProductImageRepository imageRepository,
                               ProductRepository productRepository,
                               AuditLogService auditLogService,
                               MediaUrlService mediaUrlService,
                               @Value("${duka.uploads.products-dir:uploads/products}") String productsDir) {
        this.imageRepository = imageRepository;
        this.productRepository = productRepository;
        this.auditLogService = auditLogService;
        this.mediaUrlService = mediaUrlService;
        this.root = Paths.get(productsDir).toAbsolutePath().normalize();
    }

    @Transactional
    public List<ProductImageResponse> storeImage(Long productId, Long tenantId,
                                                 MultipartFile file, Long replaceImageId) {
        ProcessedImage processed = process(file);

        Product product = productRepository.findForUpdate(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        List<ProductImage> existing =
                imageRepository.findByTenantIdAndProductIdOrderByPositionAsc(tenantId, productId);

        ProductImage replaced = null;
        int position;
        if (replaceImageId != null) {
            replaced = existing.stream()
                    .filter(image -> image.getId().equals(replaceImageId))
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException("That photo is no longer on this product"));
            if (replaced.isPrimary() && existing.size() > 1) {
                throw new BadRequestException(
                        "Make another photo the main one before replacing this one");
            }
            position = replaced.getPosition();
            imageRepository.delete(replaced);
            imageRepository.flush();
        } else if (existing.size() < MAX_IMAGES) {
            position = nextFreePosition(existing);
        } else {
            replaced = existing.stream()
                    .filter(image -> !image.isPrimary())
                    .min(Comparator
                            .comparing(ProductImage::getCreatedAt,
                                    Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(ProductImage::getId))
                    .orElseThrow(() -> new BadRequestException("All three photo slots are in use"));
            position = replaced.getPosition();
            imageRepository.delete(replaced);
            imageRepository.flush();
        }

        boolean primary = existing.isEmpty() || (replaced != null && replaced.isPrimary());

        String uuid = UUID.randomUUID().toString();
        String folder = tenantId + "/" + productId;
        String imagePath = folder + "/" + uuid + ".jpg";
        String thumbPath = folder + "/" + uuid + "_thumb.jpg";
        Path imageFile = resolve(imagePath);
        Path thumbFile = resolve(thumbPath);
        try {
            Files.createDirectories(imageFile.getParent());
            Files.write(imageFile, processed.main());
            Files.write(thumbFile, processed.thumb());
        } catch (IOException e) {
            deleteQuietly(imageFile);
            deleteQuietly(thumbFile);
            throw new BadRequestException("Could not save the photo");
        }

        try {
            imageRepository.save(ProductImage.builder()
                    .tenantId(tenantId)
                    .productId(productId)
                    .imagePath(imagePath)
                    .thumbPath(thumbPath)
                    .primary(primary)
                    .position(position)
                    .build());
            imageRepository.flush();
        } catch (RuntimeException e) {
            deleteQuietly(imageFile);
            deleteQuietly(thumbFile);
            throw e;
        }

        if (replaced != null) {
            deleteFilesAfterCommit(replaced);
        }

        auditLogService.recordTenantAction("product", productId, "IMAGE_ADD",
                "Photo added to " + product.getName(), null,
                Map.of("position", position, "primary", primary));
        return listFor(tenantId, productId);
    }

    @Transactional
    public List<ProductImageResponse> setPrimary(Long productId, Long imageId, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        ProductImage target = imageRepository.findByIdAndTenantIdAndProductId(imageId, tenantId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo", "id", imageId));
        if (!target.isPrimary()) {
            List<ProductImage> images =
                    imageRepository.findByTenantIdAndProductIdOrderByPositionAsc(tenantId, productId);
            for (ProductImage image : images) {
                image.setPrimary(image.getId().equals(imageId));
            }
            imageRepository.saveAll(images);
            auditLogService.recordTenantAction("product", productId, "IMAGE_PRIMARY",
                    "Main photo changed for " + product.getName(), null, Map.of("imageId", imageId));
        }
        return listFor(tenantId, productId);
    }

    @Transactional
    public List<ProductImageResponse> deleteImage(Long productId, Long imageId, Long tenantId) {
        Product product = productRepository.findByIdAndTenantId(productId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));
        ProductImage target = imageRepository.findByIdAndTenantIdAndProductId(imageId, tenantId, productId)
                .orElseThrow(() -> new ResourceNotFoundException("Photo", "id", imageId));

        List<ProductImage> remaining =
                imageRepository.findByTenantIdAndProductIdOrderByPositionAsc(tenantId, productId)
                        .stream()
                        .filter(image -> !image.getId().equals(imageId))
                        .collect(Collectors.toList());

        imageRepository.delete(target);
        imageRepository.flush();

        if (remaining.isEmpty() && Boolean.TRUE.equals(product.getOnline())) {
            product.setOnline(false);
            productRepository.save(product);
            log.info("Product {} taken offline: last photo removed", productId);
        }

        if (target.isPrimary() && !remaining.isEmpty()) {
            ProductImage promoted = remaining.stream()
                    .min(Comparator.comparing(ProductImage::getPosition))
                    .orElse(remaining.get(0));
            promoted.setPrimary(true);
            imageRepository.save(promoted);
        }
        deleteFilesAfterCommit(target);

        auditLogService.recordTenantAction("product", productId, "IMAGE_DELETE",
                "Photo removed from " + product.getName(), Map.of("imageId", imageId), null);
        return listFor(tenantId, productId);
    }

    @Transactional(readOnly = true)
    public List<ProductImageResponse> listFor(Long tenantId, Long productId) {
        return imageRepository.findByTenantIdAndProductIdOrderByPositionAsc(tenantId, productId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, List<ProductImageResponse>> listForAll(Long tenantId, Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return imageRepository
                .findByTenantIdAndProductIdInOrderByPositionAsc(tenantId, productIds)
                .stream()
                .collect(Collectors.groupingBy(ProductImage::getProductId,
                        Collectors.mapping(this::toResponse, Collectors.toList())));
    }

    /** Resolves a stored file for public serving; anything outside the upload root is rejected. */
    public Path resolveForServing(Long tenantId, Long productId, String fileName) {
        if (fileName == null || !fileName.matches("[A-Za-z0-9_-]+\\.jpg")) {
            throw new ResourceNotFoundException("Photo", "file", fileName);
        }
        Path file = root.resolve(tenantId.toString())
                .resolve(productId.toString())
                .resolve(fileName)
                .normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Photo", "file", fileName);
        }
        return file;
    }

    /** Weekly sweep: remove files with no matching product_images row. */
    @Scheduled(cron = "0 30 3 * * SUN")
    public void removeOrphanedFiles() {
        if (!Files.isDirectory(root)) {
            return;
        }
        Set<String> referenced = new HashSet<>();
        for (ProductImage image : imageRepository.findAll()) {
            referenced.add(image.getImagePath());
            referenced.add(image.getThumbPath());
        }
        LocalDateTime cutoff = LocalDateTime.now().minusDays(1);
        int removed = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> files = walk.filter(Files::isRegularFile).toList();
            for (Path file : files) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (referenced.contains(relative)) {
                    continue;
                }
                try {
                    if (Files.getLastModifiedTime(file).toInstant()
                            .isBefore(cutoff.atZone(ZoneId.systemDefault()).toInstant())) {
                        Files.deleteIfExists(file);
                        removed++;
                    }
                } catch (IOException ignored) {
                    // try again next sweep
                }
            }
        } catch (IOException e) {
            log.warn("Product photo cleanup failed: {}", e.getMessage());
            return;
        }
        if (removed > 0) {
            log.info("Product photo cleanup removed {} orphaned file(s)", removed);
        }
    }

    private ProductImageResponse toResponse(ProductImage image) {
        return ProductImageResponse.builder()
                .id(image.getId())
                .url(publicUrl(image.getImagePath()))
                .thumbUrl(publicUrl(image.getThumbPath()))
                .primary(image.isPrimary())
                .position(image.getPosition())
                .build();
    }

    private String publicUrl(String relativePath) {
        return mediaUrlService.absolute("/api/product-images/" + relativePath);
    }

    private int nextFreePosition(List<ProductImage> existing) {
        Set<Integer> used = existing.stream().map(ProductImage::getPosition).collect(Collectors.toSet());
        for (int slot = 1; slot <= MAX_IMAGES; slot++) {
            if (!used.contains(slot)) {
                return slot;
            }
        }
        throw new BadRequestException("All three photo slots are in use");
    }

    private ProcessedImage process(MultipartFile file) {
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
            BufferedImage main = decoded;
            if (Math.max(decoded.getWidth(), decoded.getHeight()) > MAIN_SIZE) {
                main = Thumbnails.of(decoded).size(MAIN_SIZE, MAIN_SIZE).asBufferedImage();
            }
            BufferedImage thumb = Thumbnails.of(main).size(THUMB_SIZE, THUMB_SIZE).asBufferedImage();
            return new ProcessedImage(encodeJpeg(main), encodeJpeg(thumb));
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

    private void deleteFilesAfterCommit(ProductImage image) {
        Runnable deletion = () -> {
            deleteQuietly(resolve(image.getImagePath()));
            deleteQuietly(resolve(image.getThumbPath()));
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    deletion.run();
                }
            });
        } else {
            deletion.run();
        }
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete product photo file {}: {}", file, e.getMessage());
        }
    }

    private record ProcessedImage(byte[] main, byte[] thumb) {
    }
}
