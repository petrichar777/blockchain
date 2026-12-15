package com.blockchain.demo.web.dto;

public record VerifyResult(
        boolean matched,
        boolean onChain,
        boolean verified,
        String matchType,
        int similarity,
        String message,
        String fileHash,
        WorkView work,
        boolean chainAvailable) {
}
