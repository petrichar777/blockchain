package com.blockchain.demo.service;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.blockchain.demo.domain.WorkEntity;
import com.blockchain.demo.repo.WorkRepository;
import com.blockchain.demo.service.ChainService.ChainReceipt;
import com.blockchain.demo.service.ChainService.ChainStatus;
import com.blockchain.demo.service.ChainService.ChainWork;
import com.blockchain.demo.service.DocxService.ParsedWork;
import com.blockchain.demo.storage.StorageService;
import com.blockchain.demo.storage.StorageService.StoredObject;
import com.blockchain.demo.web.dto.BatchRegisterResult;
import com.blockchain.demo.web.dto.ImportResult;
import com.blockchain.demo.web.dto.RegisterResult;
import com.blockchain.demo.web.dto.VerifyResult;
import com.blockchain.demo.web.dto.WorkView;

@Service
public class WorkService {

    private static final Logger log = LoggerFactory.getLogger(WorkService.class);

    private final WorkRepository repository;
    private final DocxService docxService;
    private final ChainService chainService;
    private final HashService hashService;
    private final PerceptualHashService perceptualHashService;
    private final StorageService storageService;

    public WorkService(WorkRepository repository,
                       DocxService docxService,
                       ChainService chainService,
                       HashService hashService,
                       PerceptualHashService perceptualHashService,
                       StorageService storageService) {
        this.repository = repository;
        this.docxService = docxService;
        this.chainService = chainService;
        this.hashService = hashService;
        this.perceptualHashService = perceptualHashService;
        this.storageService = storageService;
    }

    /** 导入确权文档：解析作品信息与图片，上传对象存储并入库；已上链作品不会被重复导入覆盖 */
    @Transactional
    public ImportResult importDocx(MultipartFile file) throws IOException {
        List<ParsedWork> parsed = docxService.parse(file.getInputStream(), file.getOriginalFilename());

        int created = 0;
        int updated = 0;
        int skipped = 0;
        List<WorkEntity> saved = new ArrayList<>();

        for (ParsedWork item : parsed) {
            Optional<WorkEntity> existing = repository.findByAssetId(item.assetId());
            if (existing.isPresent() && "ON_CHAIN".equals(existing.get().getStatus())) {
                WorkEntity entity = existing.get();
                // 已上链作品不覆盖指纹，仅补齐历史数据缺失的感知哈希
                if (entity.getPhash() == null) {
                    entity.setPhash(perceptualHashService.dhash(item.imageBytes()));
                    entity.setUpdatedAt(LocalDateTime.now());
                    repository.save(entity);
                }
                skipped++;
                saved.add(entity);
                log.warn("作品已上链，跳过覆盖：{} {}", item.code(), item.title());
                continue;
            }

            String extension = detectExtension(item.imageBytes());
            String fileName = item.assetId().substring(2) + "." + extension;
            StoredObject stored = storageService.put(fileName, item.imageBytes(), contentType(extension));

            WorkEntity entity = existing.orElseGet(WorkEntity::new);
            boolean isNew = existing.isEmpty();
            if (isNew) {
                entity.setAssetId(item.assetId());
                entity.setStatus("PENDING");
                created++;
            } else {
                updated++;
            }
            entity.setCode(item.code());
            entity.setCreator(item.creator());
            entity.setTitle(item.title());
            entity.setDimension(item.dimension());
            entity.setMaterial(item.material());
            entity.setCreatedDate(item.createdDate());
            entity.setFileHash(item.fileHash());
            entity.setMetaHash(item.metaHash());
            entity.setPhash(perceptualHashService.dhash(item.imageBytes()));
            entity.setImageFile(stored.key());
            entity.setImageUrl(stored.url());
            entity.setUpdatedAt(LocalDateTime.now());
            if (isNew) {
                syncChainState(entity);
            }
            saved.add(repository.save(entity));
        }

        return new ImportResult(parsed.size(), created, updated, skipped,
                saved.stream().map(WorkView::from).toList());
    }

    public List<WorkView> list() {
        return repository.findAllByOrderByIdAsc().stream().map(WorkView::from).toList();
    }

    public WorkView get(Long id) {
        return WorkView.from(find(id));
    }

    public RegisterResult register(Long id) {
        WorkEntity entity = find(id);
        if ("ON_CHAIN".equals(entity.getStatus()) && entity.getTxHash() != null) {
            return new RegisterResult(entity.getId(), entity.getCode(), true, entity.getTxHash(),
                    entity.getBlockNumber(), entity.getRegisteredAt(), "该作品已上链，无需重复登记");
        }

        try {
            ChainReceipt receipt = chainService.register(entity.getAssetId(), entity.getFileHash(), entity.getMetaHash());
            entity.setTxHash(receipt.txHash());
            entity.setBlockNumber(receipt.blockNumber());
            entity.setRegisteredAt(receipt.chainTime());
            entity.setStatus("ON_CHAIN");
            entity.setUpdatedAt(LocalDateTime.now());
            repository.save(entity);
            return new RegisterResult(entity.getId(), entity.getCode(), true, receipt.txHash(),
                    receipt.blockNumber(), receipt.chainTime(), "上链成功");
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? "上链失败" : e.getMessage();
            if (message.contains("ALREADY_REGISTERED") && syncChainState(entity)) {
                repository.save(entity);
                return new RegisterResult(entity.getId(), entity.getCode(), true, entity.getTxHash(),
                        entity.getBlockNumber(), entity.getRegisteredAt(), "链上已存在该作品登记，已同步链上状态");
            }
            log.warn("作品上链失败 id={} code={}: {}", id, entity.getCode(), message);
            return new RegisterResult(entity.getId(), entity.getCode(), false, null, null, null, message);
        }
    }

    public BatchRegisterResult registerAll() {
        List<WorkEntity> pending = repository.findAllByOrderByIdAsc().stream()
                .filter(entity -> !"ON_CHAIN".equals(entity.getStatus()))
                .toList();
        List<RegisterResult> results = new ArrayList<>();
        int success = 0;
        for (WorkEntity entity : pending) {
            RegisterResult result = register(entity.getId());
            if (result.success()) {
                success++;
            }
            results.add(result);
        }
        return new BatchRegisterResult(pending.size(), success, pending.size() - success, results);
    }

    /** 图片验真：优先按 SHA-256 精确匹配，未命中时用感知哈希做视觉匹配 */
    public VerifyResult verify(byte[] imageBytes) {
        String fileHash = hashService.sha256Hex(imageBytes);
        Optional<WorkEntity> exact = repository.findByFileHash(fileHash);

        WorkEntity entity;
        String matchType;
        int similarity;
        if (exact.isPresent()) {
            entity = exact.get();
            matchType = "EXACT";
            similarity = 100;
        } else {
            VisualMatch visual = findVisualMatch(imageBytes);
            if (visual == null) {
                ChainStatus status = chainService.status();
                return new VerifyResult(false, false, false, "NONE", 0,
                        "未找到匹配的作品：字节指纹不一致，且没有视觉相似度足够的登记作品",
                        fileHash, null, status.connected());
            }
            entity = visual.work();
            matchType = "VISUAL";
            similarity = visual.similarity();
        }

        ChainStatus status = chainService.status();
        if (!status.connected()) {
            String message = "EXACT".equals(matchType)
                    ? "链节点不可用：已完成本地字节指纹匹配，但无法校验链上记录"
                    : "链节点不可用：已找到视觉相似作品，但无法校验链上记录";
            return new VerifyResult(true, false, false, matchType, similarity, message,
                    fileHash, WorkView.from(entity), false);
        }

        try {
            ChainWork chainWork = chainService.getWork(entity.getAssetId());
            boolean onChain = chainWork.exists();
            boolean chainConsistent = onChain && chainWork.fileHash().equalsIgnoreCase(entity.getFileHash());
            if (!chainConsistent) {
                String message = onChain
                        ? "验证失败：链上指纹与本地记录不一致"
                        : "该作品已入库但尚未上链登记";
                return new VerifyResult(true, onChain, false, matchType, similarity, message,
                        fileHash, WorkView.from(entity), true);
            }

            String message = "EXACT".equals(matchType)
                    ? "验证通过：图片字节指纹与链上登记一致，确权有效"
                    : String.format("视觉一致：与《%s》登记图片相似度 %d%%，但文件字节不同（可能经过缩放或重新压缩），链上登记指纹一致",
                            entity.getTitle(), similarity);
            return new VerifyResult(true, true, true, matchType, similarity, message,
                    fileHash, WorkView.from(entity), true);
        } catch (RuntimeException e) {
            return new VerifyResult(true, false, false, matchType, similarity,
                    "链上查询失败：" + e.getMessage(), fileHash, WorkView.from(entity), false);
        }
    }

    /** 在所有已登记作品中寻找 dHash 距离最小且低于阈值的作品 */
    private VisualMatch findVisualMatch(byte[] imageBytes) {
        String targetHash = perceptualHashService.dhash(imageBytes);
        if (targetHash == null) {
            return null;
        }
        WorkEntity best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (WorkEntity work : repository.findAllByOrderByIdAsc()) {
            if (work.getPhash() == null) {
                continue;
            }
            int distance = perceptualHashService.distance(targetHash, work.getPhash());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = work;
            }
        }
        if (best == null || bestDistance > PerceptualHashService.VISUAL_THRESHOLD) {
            return null;
        }
        return new VisualMatch(best, perceptualHashService.similarity(targetHash, best.getPhash()));
    }

    private record VisualMatch(WorkEntity work, int similarity) {
    }

    private WorkEntity find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("作品不存在：" + id));
    }

    /**
     * 从链上回填状态：用于更换数据库后重新导入，避免链上已登记的作品被误判为待上链。
     * 仅当链上存在相同作品编号且图片指纹一致时才同步。
     */
    private boolean syncChainState(WorkEntity entity) {
        try {
            if (!chainService.status().connected()) {
                return false;
            }
            ChainWork chainWork = chainService.getWork(entity.getAssetId());
            if (!chainWork.exists() || !chainWork.fileHash().equalsIgnoreCase(entity.getFileHash())) {
                return false;
            }
            entity.setStatus("ON_CHAIN");
            entity.setRegisteredAt(LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(chainWork.registeredAt()), ZoneId.systemDefault()));
            entity.setUpdatedAt(LocalDateTime.now());
            log.info("已从链上同步作品状态：{} {}", entity.getCode(), entity.getTitle());
            return true;
        } catch (RuntimeException e) {
            log.warn("从链上同步作品状态失败 {}: {}", entity.getCode(), e.getMessage());
            return false;
        }
    }

    private String contentType(String extension) {
        return switch (extension) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            default -> "image/jpeg";
        };
    }

    private String detectExtension(byte[] data) {
        if (data.length > 8
                && (data[0] & 0xFF) == 0x89
                && data[1] == 'P' && data[2] == 'N' && data[3] == 'G') {
            return "png";
        }
        if (data.length > 4 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F') {
            return "gif";
        }
        return "jpg";
    }
}
