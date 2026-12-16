package com.civicpulse;
import java.io.IOException;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/api/uploads")
public class MediaUploadController {
    private final UploadService uploads;
    private final ActorContext actors;
    public MediaUploadController(UploadService uploads,ActorContext actors) {this.uploads=uploads;this.actors=actors;}
    @PostMapping(consumes="multipart/form-data") @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public Map<String,String> upload(@RequestParam MultipartFile file,HttpServletRequest request) throws IOException {
        return Map.of("url",uploads.store(file,actors.current(request).id));
    }
}
