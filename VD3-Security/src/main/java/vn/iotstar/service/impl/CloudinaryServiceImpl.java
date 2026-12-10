package vn.iotstar.service.impl;

import com.cloudinary.Cloudinary;
import java.io.IOException;
import java.util.Map;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.CloudinaryUploadResult;

@Service
@RequiredArgsConstructor
public class CloudinaryServiceImpl implements CloudinaryService {
    private final Cloudinary cloudinary;

    @Override
    public CloudinaryUploadResult upload(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 10 * 1024 * 1024) {
            throw new IllegalArgumentException("Hãy chọn ảnh có kích thước tối đa 10 MB.");
        }
        try (var stream = file.getInputStream(); var input = ImageIO.createImageInputStream(stream)) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Chỉ chấp nhận ảnh JPEG, PNG hoặc GIF.");
            }
            var reader = readers.next();
            try {
                if (!java.util.Set.of("JPEG", "PNG", "GIF").contains(reader.getFormatName().toUpperCase(java.util.Locale.ROOT))) {
                    throw new IllegalArgumentException("Chỉ chấp nhận ảnh JPEG, PNG hoặc GIF.");
                }
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 25_000_000) {
                    throw new IllegalArgumentException("Ảnh vượt quá 25 triệu điểm ảnh.");
                }
            } finally {
                reader.dispose();
            }
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(),
                Map.of("folder", "shop/products", "resource_type", "image"));
            if (result.get("secure_url") instanceof String url && result.get("public_id") instanceof String id) {
                return new CloudinaryUploadResult(url, id);
            }
            throw new IllegalStateException("Cloudinary không trả về thông tin ảnh.");
        } catch (IOException e) {
            throw new IllegalStateException("Không thể đọc hoặc tải ảnh lên Cloudinary.");
        }
    }

    @Override
    public void delete(String publicId) {
        if (publicId == null || publicId.isBlank()) return;
        try {
            Map<?, ?> result = cloudinary.uploader().destroy(publicId,
                Map.of("resource_type", "image", "invalidate", true));
            String status = String.valueOf(result.get("result"));
            if (!status.equals("ok") && !status.equals("not found")) {
                throw new IllegalStateException("Không thể xóa ảnh Cloudinary.");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không thể xóa ảnh Cloudinary.");
        }
    }
}
