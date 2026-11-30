package com.aifilm.infra.oauth;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.interfaces.RSAPublicKey;

final class TestIdTokenSigner {

    private static final String KEY_ID = "aifilm-test-key";

    private final RSAKey rsaKey;

    TestIdTokenSigner() {
        try {
            // RSA 공개키와 개인키를 한쌍으로 생성 (개인 키로 ID 토큰에 서명, 짝이 되는 공개 키로 서명이 맞는지 검증한다)
            this.rsaKey = new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException("테스트용 RSA 키를 만들 수 없습니다.", e);
        }
    }

    RSAPublicKey publicKey() {
        try {
            return rsaKey.toRSAPublicKey();
        } catch (JOSEException e) {
            throw new IllegalStateException("테스트용 공개 키를 꺼낼 수 없습니다.", e);
        }
    }

    String sign(JWTClaimsSet claims) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(), claims);
            jwt.sign(new RSASSASigner(rsaKey));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("테스트용 ID 토큰에 서명할 수 없습니다.", e);
        }
    }
}
