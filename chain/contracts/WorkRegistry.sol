// SPDX-License-Identifier: MIT
pragma solidity ^0.8.24;

/// @title 数字作品确权登记
/// @notice 链上仅保存作品指纹（SHA-256）、元数据摘要、登记人与区块时间，不保存图片本身
contract WorkRegistry {
    struct WorkRecord {
        bytes32 fileHash;
        bytes32 metaHash;
        address owner;
        uint64 registeredAt;
        bool exists;
    }

    mapping(bytes32 => WorkRecord) private records;

    event WorkRegistered(
        bytes32 indexed assetId,
        bytes32 fileHash,
        address indexed owner,
        uint64 registeredAt
    );

    /// @notice 登记作品指纹，同一 assetId 只允许登记一次
    function register(bytes32 assetId, bytes32 fileHash, bytes32 metaHash) external {
        require(assetId != bytes32(0), "EMPTY_ASSET_ID");
        require(fileHash != bytes32(0), "EMPTY_FILE_HASH");
        require(!records[assetId].exists, "ALREADY_REGISTERED");

        uint64 nowTs = uint64(block.timestamp);
        records[assetId] = WorkRecord(fileHash, metaHash, msg.sender, nowTs, true);
        emit WorkRegistered(assetId, fileHash, msg.sender, nowTs);
    }

    /// @notice 查询登记信息
    function getWork(bytes32 assetId)
        external
        view
        returns (
            bytes32 fileHash,
            bytes32 metaHash,
            address owner,
            uint64 registeredAt,
            bool exists
        )
    {
        WorkRecord memory r = records[assetId];
        return (r.fileHash, r.metaHash, r.owner, r.registeredAt, r.exists);
    }

    /// @notice 校验指纹是否与链上登记一致
    function verify(bytes32 assetId, bytes32 fileHash) external view returns (bool) {
        WorkRecord memory r = records[assetId];
        return r.exists && r.fileHash == fileHash;
    }

    function exists(bytes32 assetId) external view returns (bool) {
        return records[assetId].exists;
    }
}
