package vn.stu.mvp.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import vn.stu.mvp.common.BadRequestException;

/** Lưu ảnh đại diện và logo vào thư mục trên máy chủ, phục vụ lại ở /uploads/**. */
@Service
public class FileStorageService {

    static final long MAX_SIZE = 5L * 1024 * 1024;
    static final Set<String> FOLDERS = Set.of("avatars", "logos");
    static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    public record StoredFile(String fileName, String folder, String fileUrl, long size) {
    }

    private final Path baseDir;

    public FileStorageService(@Value("${app.upload.base-dir}") String baseDir) {
        this.baseDir = Path.of(baseDir).toAbsolutePath().normalize();
    }

    public Path baseDir() {
        return baseDir;
    }

    public StoredFile store(MultipartFile file, String folder) {
        if (folder == null || !FOLDERS.contains(folder)) {
            throw new BadRequestException("Thư mục chỉ được là avatars hoặc logos");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Chưa chọn tệp để tải lên");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BadRequestException("Tệp vượt quá dung lượng cho phép (5 MB)");
        }
        String name = sanitize(file.getOriginalFilename());
        int dot = name.lastIndexOf('.');
        String extension = dot < 0 ? "" : name.substring(dot + 1).toLowerCase();
        if (!EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Chỉ nhận ảnh jpg, jpeg, png, gif hoặc webp");
        }
        String storedName = System.currentTimeMillis() + "_" + name;
        Path target = baseDir.resolve(folder).resolve(storedName).normalize();
        if (!target.startsWith(baseDir)) {
            throw new BadRequestException("Tên tệp không hợp lệ");
        }
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được tệp", e);
        }
        return new StoredFile(storedName, folder, "/uploads/" + folder + "/" + storedName, file.getSize());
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
