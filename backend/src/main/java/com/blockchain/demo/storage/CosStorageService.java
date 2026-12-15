package com.blockchain.demo.storage;

import java.io.ByteArrayInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.blockchain.demo.config.CosProperties;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.http.HttpProtocol;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.region.Region;

import jakarta.annotation.PreDestroy;

@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "cos")
public class CosStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(CosStorageService.class);

    private final CosProperties properties;
    private final COSClient cosClient;

    public CosStorageService(CosProperties properties) {
        require(properties.getSecretId(), "COS_SECRET_ID");
        require(properties.getSecretKey(), "COS_SECRET_KEY");
        require(properties.getBucket(), "COS_BUCKET");
        require(properties.getRegion(), "COS_REGION");

        this.properties = properties;
        COSCredentials credentials = new BasicCOSCredentials(properties.getSecretId(), properties.getSecretKey());
        ClientConfig clientConfig = new ClientConfig(new Region(properties.getRegion()));
        clientConfig.setHttpProtocol(HttpProtocol.https);
        this.cosClient = new COSClient(credentials, clientConfig);
    }

    @Override
    public StoredObject put(String fileName, byte[] data, String contentType) {
        String key = normalizePrefix(properties.getKeyPrefix()) + fileName;
        ObjectMetadata metadata = new ObjectMetadata();
        metadata.setContentLength(data.length);
        metadata.setContentType(contentType);

        try {
            PutObjectRequest request = new PutObjectRequest(
                    properties.getBucket(), key, new ByteArrayInputStream(data), metadata);
            cosClient.putObject(request);
        } catch (Exception e) {
            throw new IllegalStateException("上传腾讯云 COS 失败：" + e.getMessage(), e);
        }

        try {
            cosClient.setObjectAcl(properties.getBucket(), key, CannedAccessControlList.PublicRead);
        } catch (Exception e) {
            log.warn("设置 COS 对象公共读失败，请检查 Bucket 权限或 CDN 配置：{}", e.getMessage());
        }

        return new StoredObject(key, publicUrl(key));
    }

    private String publicUrl(String key) {
        String domain = properties.getDomain();
        if (domain != null && !domain.isBlank()) {
            return trimTrailingSlash(domain.trim()) + "/" + key;
        }
        return "https://" + properties.getBucket() + ".cos." + properties.getRegion() + ".myqcloud.com/" + key;
    }

    private String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        String value = prefix.trim();
        return value.endsWith("/") ? value : value + "/";
    }

    private String trimTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }

    private void require(String value, String envName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("缺少 COS 配置，请设置环境变量：" + envName);
        }
    }

    @PreDestroy
    public void shutdown() {
        try {
            cosClient.shutdown();
        } catch (Exception ignored) {
            // 关闭失败不影响进程退出
        }
    }
}
