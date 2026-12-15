package vn.stu.mvp.file;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import vn.stu.mvp.file.FileStorageService.StoredFile;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService storage;

    public FileController(FileStorageService storage) {
        this.storage = storage;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public StoredFile upload(@RequestParam(value = "file", required = false) MultipartFile file,
                             @RequestParam(value = "folder", required = false) String folder) {
        return storage.store(file, folder);
    }

    /**
     * Xem ảnh: cần đăng nhập (ảnh hồ sơ không công khai); giao diện tải bằng token rồi hiển thị. id không đổi nên cho
     * trình duyệt của người dùng lưu đệm 1 ngày (private: proxy / CDN không lưu).
     */
    @org.springframework.web.bind.annotation.GetMapping("/{id:\\d+}")
    public org.springframework.http.ResponseEntity<byte[]> image(@org.springframework.web.bind.annotation.PathVariable Long id) {
        StoredImage img = storage.get(id);
        return org.springframework.http.ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(img.getContentType()))
                .cacheControl(org.springframework.http.CacheControl.maxAge(java.time.Duration.ofDays(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .body(img.getData());
    }

    /** Ảnh cũ lưu trên ổ đĩa (trước bản 2.12.0): vẫn phục vụ ở /uploads/{thư mục}/{tên tệp} nếu máy chủ còn giữ tệp. */
    @Configuration
    static class UploadsResourceConfig implements WebMvcConfigurer {

        private final FileStorageService storage;

        UploadsResourceConfig(FileStorageService storage) {
            this.storage = storage;
        }

        @Override
        public void addResourceHandlers(ResourceHandlerRegistry registry) {
            String location = storage.baseDir().toUri().toString();
            registry.addResourceHandler("/uploads/**")
                    .addResourceLocations(location.endsWith("/") ? location : location + "/");
        }
    }
}
