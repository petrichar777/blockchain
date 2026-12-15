package com.blockchain.demo.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.blockchain.demo.domain.WorkEntity;

public interface WorkRepository extends JpaRepository<WorkEntity, Long> {

    Optional<WorkEntity> findByAssetId(String assetId);

    Optional<WorkEntity> findByFileHash(String fileHash);

    List<WorkEntity> findAllByOrderByIdAsc();
}
