package vn.io.ajarline.media.api;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = MediaFileController.class)
public class MediaFileExceptionHandler {

    @ExceptionHandler(MediaFileNotFoundException.class)
    ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
