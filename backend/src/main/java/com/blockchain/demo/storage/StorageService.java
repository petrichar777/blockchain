package com.blockchain.demo.storage;

/** 图片存储抽象：本地磁盘与腾讯云 COS 共用同一接口 */
public interface StorageService {

    StoredObject put(String fileName, byte[] data, String contentType);

    record StoredObject(String key, String url) {
    }
}
