package com.blockchain.demo.web.dto;

import java.time.LocalDateTime;

import com.blockchain.demo.domain.WorkEntity;

public record WorkView(
        Long id,
        String code,
        String creator,
        String title,
        String dimension,
        String material,
        String createdDate,
        String assetId,
        String fileHash,
        String metaHash,
        String imageUrl,
        String txHash,
        Long blockNumber,
        LocalDateTime registeredAt,
        String status) {

    public static WorkView from(WorkEntity entity) {
        return new WorkView(
                entity.getId(),
                entity.getCode(),
                entity.getCreator(),
                entity.getTitle(),
                entity.getDimension(),
                entity.getMaterial(),
                entity.getCreatedDate(),
                entity.getAssetId(),
                entity.getFileHash(),
                entity.getMetaHash(),
                entity.getImageUrl(),
                entity.getTxHash(),
                entity.getBlockNumber(),
                entity.getRegisteredAt(),
                entity.getStatus());
    }
}
