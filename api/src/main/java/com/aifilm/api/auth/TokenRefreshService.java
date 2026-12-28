package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.TokenRefreshResponse;
import com.aifilm.common.error.BusinessException;
import com.aifilm.domain.auth.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 트랜잭션을 걸지 않는다. RefreshTokenRotator의 트랜잭션이 커밋된 뒤에 401을 던져야 세션 폐기가 남는다.
@Service
@RequiredArgsConstructor
public class TokenRefreshService {

    private final RefreshTokenRotator refreshTokenRotator;

    public TokenRefreshResponse refreshTokens(String rawRefreshToken) {
        return refreshTokenRotator.rotate(rawRefreshToken)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));
    }
}
