package com.civicpulse;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;


@Service
public class UploadService {
    private final Path root;
    private final MongoTemplate mongo;
    public UploadService(@Value("${app.upload.dir}") String path, MongoTemplate mongo) throws IOException {
        root=Path.of(path).toAbsolutePath().normalize();Files.createDirectories(root);this.mongo=mongo;
    }
    public String store(MultipartFile file, String ownerId) throws IOException {
        if(file.isEmpty()||file.getSize()>5*1024*1024) throw ApiException.badRequest("Choose a PNG or JPEG photo smaller than 5 MB.");
        BufferedImage image;
        try(var stream=ImageIO.createImageInputStream(file.getInputStream())) {
            var readers=ImageIO.getImageReaders(stream);
            if(!readers.hasNext()) throw ApiException.badRequest("Invalid image. Use PNG or JPEG.");
            var reader=readers.next();
            try {
                String format=reader.getFormatName();
                if(!format.equalsIgnoreCase("PNG")&&!format.equalsIgnoreCase("JPEG")) throw ApiException.badRequest("Only PNG and JPEG are supported.");
                reader.setInput(stream);
                if((long)reader.getWidth(0)*reader.getHeight(0)>16_000_000) throw ApiException.badRequest("Photo must be at most 16 megapixels.");
                image=reader.read(0);
            } finally {reader.dispose();}
        }
        String name=UUID.randomUUID()+".png";Path destination=root.resolve(name);
        ImageIO.write(image,"png",destination.toFile());
        Upload upload=new Upload();upload.id=name;upload.ownerId=ownerId;upload.url="/uploads/"+name;
        try { mongo.save(upload); } catch(RuntimeException e) {Files.deleteIfExists(destination);throw e;}
        return upload.url;
    }
    public void requireOwned(String url, String userId) {
        if(!mongo.exists(Query.query(Criteria.where("url").is(url).and("ownerId").is(userId)),Upload.class))
            throw ApiException.badRequest("Upload a photo from your account before attaching it.");
    }
}

