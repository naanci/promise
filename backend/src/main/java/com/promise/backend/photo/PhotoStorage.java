package com.promise.backend.photo;

import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Component
public class PhotoStorage {
    private static final Duration URL_LIFETIME = Duration.ofHours(1);

    private final S3Client s3;
    private final S3Presigner presigner;
    private final String bucket;

    public PhotoStorage(S3Client s3, S3Presigner presigner, @Value("${storage.bucket}") String bucket) {
        this.s3 = s3;
        this.presigner = presigner;
        this.bucket = bucket;
    }

    public String store(byte[] jpeg) {
        String key = "shares/" + UUID.randomUUID() + ".jpg";
        s3.putObject(request -> request.bucket(bucket).key(key).contentType("image/jpeg"), RequestBody.fromBytes(jpeg));
        return key;
    }

    public void delete(String key) {
        s3.deleteObject(request -> request.bucket(bucket).key(key));
    }

    public String temporaryUrl(String key) {
        return presigner
                .presignGetObject(presign -> presign.signatureDuration(URL_LIFETIME)
                        .getObjectRequest(request -> request.bucket(bucket).key(key)))
                .url()
                .toString();
    }
}
