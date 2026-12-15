package com.blockchain.demo.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HashServiceTest {

    private final HashService hashService = new HashService();

    @Test
    void sha256ShouldMatchKnownVector() {
        assertThat(hashService.sha256Hex("abc"))
                .isEqualTo("0xba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void assetAndMetaHashShouldBeDeterministicAndDifferent() {
        String canonical = "作品一|魏心田|大家庭·祥容|80cm×80cm|布面油彩|2023-04-01";

        String assetId1 = hashService.assetId(canonical);
        String assetId2 = hashService.assetId(canonical);

        assertThat(assetId1).isEqualTo(assetId2).startsWith("0x").hasSize(66);
        assertThat(hashService.metaHash(canonical)).isNotEqualTo(assetId1);
    }
}
