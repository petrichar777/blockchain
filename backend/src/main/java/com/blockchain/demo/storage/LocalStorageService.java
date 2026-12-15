package com.blockchain.demo.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path uploadDir;

    public LocalStorageService(@Value("${storage.upload-dir:./data/images}") String uploadDir) {
        this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Override
    public StoredObject put(String fileName, byte[] data, String contentType) {
        try {
            Files.createDirectories(uploadDir);
            Files.write(uploadDir.resolve(fileName), data,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            return new StoredObject(fileName, "/images/" + fileName);
        } catch (IOException e) {
            throw new IllegalStateException("图片写入本地磁盘失败：" + e.getMessage(), e);
        }
    }
}
