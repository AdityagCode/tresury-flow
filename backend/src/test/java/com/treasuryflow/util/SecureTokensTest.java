package com.treasuryflow.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SecureTokensTest {

    @Test
    void tokensAreUniqueAndUrlSafe() {
        String first = SecureTokens.newToken();
        String second = SecureTokens.newToken();

        assertThat(first).isNotEqualTo(second).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void sha256IsStableSixtyFourHexCharacters() {
        String hash = SecureTokens.sha256("abc");

        assertThat(hash)
                .hasSize(64)
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }
}
