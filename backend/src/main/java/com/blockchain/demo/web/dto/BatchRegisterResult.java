package com.blockchain.demo.web.dto;

import java.util.List;

public record BatchRegisterResult(int total, int success, int failed, List<RegisterResult> items) {
}
