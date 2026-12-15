package vn.stu.mvp.file;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.NotFoundException;

/**
 * Lưu ảnh đại diện và logo trong cơ sở dữ liệu (bảng stored_files), phục vụ ở GET /api/files/{id}. Ổ đĩa của host bị
 * xóa mỗi lần deploy nên không lưu file ra đĩa nữa; thư mục /uploads chỉ còn phục vụ ảnh cũ nếu máy chủ còn giữ.
 * Kiểu ảnh xác định theo nội dung tệp (chữ ký đầu tệp), không tin tên tệp hay Content-Type trình duyệt gửi.
 */
@Service
public class FileStorageService {

    /** Trình duyệt đã thu nhỏ ảnh (thường dưới 300 KB); máy chủ nhận tối đa 1 MB. */
    static final long MAX_SIZE = 1024L * 1024;
    static final Set<String> FOLDERS = Set.of("avatars", "logos");
    static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    public record StoredFile(String fileName, String folder, String fileUrl, long size) {
    }

    private final Path baseDir;
    private final StoredImageRepository images;

    public FileStorageService(@Value("${app.upload.base-dir}") String baseDir, StoredImageRepository images) {
        this.baseDir = Path.of(baseDir).toAbsolutePath().normalize();
        this.images = images;
    }

    public Path baseDir() {
        return baseDir;
    }

    @Transactional
    public StoredFile store(MultipartFile file, String folder) {
        if (folder == null || !FOLDERS.contains(folder)) {
            throw new BadRequestException("Thư mục chỉ được là avatars hoặc logos");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Chưa chọn tệp để tải lên");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BadRequestException("Ảnh vượt quá 1 MB sau khi thu nhỏ. Hãy chọn ảnh khác.");
        }
        String name = sanitize(file.getOriginalFilename());
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
        if (!EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Chỉ nhận ảnh jpg, jpeg, png, gif hoặc webp");
        }
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được tệp", e);
        }
        String type = imageType(data);
        if (type == null) throw new BadRequestException("Tệp không phải ảnh jpg, png, gif hoặc webp");
        StoredImage saved = images.save(new StoredImage(folder, name.length() > 150 ? name.substring(name.length() - 150) : name, type, data));
        return new StoredFile(name, folder, "/api/files/" + saved.getId(), data.length);
    }

    @Transactional(readOnly = true)
    public StoredImage get(Long id) {
        return images.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy ảnh có id " + id));
    }

    /** Kiểu ảnh theo chữ ký đầu tệp; null nếu không phải ảnh được nhận. */
    static String imageType(byte[] d) {
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) return "image/png";
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (d.length >= 6 && d[0] == 'G' && d[1] == 'I' && d[2] == 'F' && d[3] == '8') return "image/gif";
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return null;
    }

    /** Bỏ phần đường dẫn và mọi ký tự ngoài chữ, số, gạch, chấm để tên tệp không thể trỏ ra ngoài thư mục. */
    static String sanitize(String original) {
        if (original == null) throw new BadRequestException("Tên tệp không hợp lệ");
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        name = name.replaceAll("\\.{2,}", ".");
        if (name.isBlank() || name.startsWith(".")) throw new BadRequestException("Tên tệp không hợp lệ");
        if (name.length() > 100) name = name.substring(name.length() - 100);
        return name;
    }
}
