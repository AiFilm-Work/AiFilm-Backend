package com.aifilm.api.auth.token;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RefreshTokenHasherTest {

    @Test
    void 해시는_SHA_256_해시함수를_통해_정확히_16진수_64자로_만들어진다() {
        // when
        String hash = RefreshTokenHasher.hash("abc");

        // then
        // 알려진 "abc"의 SHA-256값을 사용해 SHA-256이 제대로 사용됐는지 확인한다.
        assertThat(hash).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(hash).matches("[0-9a-f]{64}");
    }
}
