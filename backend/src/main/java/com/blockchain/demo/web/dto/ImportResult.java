package com.blockchain.demo.web.dto;

import java.util.List;

public record ImportResult(int total, int created, int updated, int skipped, List<WorkView> works) {
}
