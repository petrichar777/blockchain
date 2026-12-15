package com.blockchain.demo.web.dto;

import java.time.LocalDateTime;

public record RegisterResult(
        Long id,
        String code,
        boolean success,
        String txHash,
        Long blockNumber,
        LocalDateTime registeredAt,
        String message) {
}
