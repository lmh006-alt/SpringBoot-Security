package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.entity.Product;
import vn.iotstar.mapper.ProductMapper;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.ProductService;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {
    private final ProductRepository products;
    private final UserRepository users;
    private final ProductMapper mapper;
    private final CloudinaryService images;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductDTO> findAll(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100),
            Sort.by(Sort.Direction.DESC, "id"));
        return products.search(keyword, pageable).map(mapper::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDTO findById(Long id) {
        return products.findById(id).map(mapper::toDTO)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Product không tồn tại."));
    }

    @Override
    @Transactional
    public ProductDTO create(ProductDTO dto, MultipartFile image, Long ownerId) {
        var owner = users.findById(ownerId)
            .orElseThrow(() -> new AccessDeniedException("Tài khoản không còn tồn tại."));
        Product product = mapper.toEntity(dto);
        product.setUser(owner);
        setImage(product, image);
        return mapper.toDTO(products.saveAndFlush(product));
    }

    @Override
    @Transactional
    public ProductDTO update(Long id, ProductDTO dto, MultipartFile image, Long actorId, boolean admin) {
        Product product = editableProduct(id, actorId, admin);
        product.setName(dto.getName());
        product.setDescription(dto.getDescription());
        product.setPrice(dto.getPrice());
        setImage(product, image);
        return mapper.toDTO(product);
    }

    @Override
    @Transactional
    public void delete(Long id, Long actorId, boolean admin) {
        Product product = editableProduct(id, actorId, admin);
        cleanImageAfterTransaction(product.getImagePublicId(), null);
        products.delete(product);
    }

    private Product editableProduct(Long id, Long actorId, boolean admin) {
        Product product = products.lockById(id)
            .orElseThrow(() -> new IllegalArgumentException("Product không tồn tại."));
        if (!admin && !product.getUser().getId().equals(actorId)) {
            throw new AccessDeniedException("Bạn không có quyền sửa sản phẩm này.");
        }
        return product;
    }

    private void setImage(Product product, MultipartFile file) {
        if (file == null || file.isEmpty()) return;
        var upload = images.upload(file);
        cleanImageAfterTransaction(product.getImagePublicId(), upload.publicId());
        product.setImageUrl(upload.url());
        product.setImagePublicId(upload.publicId());
    }

    private void cleanImageAfterTransaction(String oldId, String newId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    images.delete(oldId);
                } catch (IllegalStateException e) {
                    log.warn("Không xóa được ảnh Cloudinary {}", oldId);
                    throw new ImageCleanupException();
                }
            }

            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_ROLLED_BACK || newId == null) return;
                try {
                    images.delete(newId);
                } catch (IllegalStateException e) {
                    log.warn("Không dọn được ảnh Cloudinary {}", newId);
                }
            }
        });
    }

    public static class ImageCleanupException extends RuntimeException {
        public ImageCleanupException() {
            super("Thay đổi đã được lưu, nhưng ảnh cũ chưa được xóa khỏi Cloudinary.");
        }
    }

    @Override
    public long countProducts() {
        return products.count();
    }

    @Override
    public long countByUser(Long userId) {
        return products.countByUserId(userId);
    }
}
