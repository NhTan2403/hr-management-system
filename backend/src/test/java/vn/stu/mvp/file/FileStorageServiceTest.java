package vn.stu.mvp.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import vn.stu.mvp.common.BadRequestException;

class FileStorageServiceTest {

    @Test
    void sanitizeKeepsOnlyTheSafeFileName() {
        assertEquals("avatar.png", FileStorageService.sanitize("avatar.png"));
        assertEquals("passwd.png", FileStorageService.sanitize("../../etc/passwd.png"));
        assertEquals("evil.png", FileStorageService.sanitize("C:\\Users\\x\\evil.png"));
        assertEquals("a_b_c_.jpg", FileStorageService.sanitize("a b(c).jpg"));
        assertEquals("a.png", FileStorageService.sanitize("a....png"));
    }

    @Test
    void sanitizeRejectsNamesWithNothingLeft() {
        assertThrows(BadRequestException.class, () -> FileStorageService.sanitize(null));
        assertThrows(BadRequestException.class, () -> FileStorageService.sanitize(""));
        assertThrows(BadRequestException.class, () -> FileStorageService.sanitize(".htaccess"));
        assertThrows(BadRequestException.class, () -> FileStorageService.sanitize("thu-muc/"));
    }
}
