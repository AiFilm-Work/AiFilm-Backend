package com.aifilm.api.auth;

import com.aifilm.api.auth.dto.LoginResponse;
import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.api.auth.token.AuthTokenProperties;
import com.aifilm.api.auth.token.RefreshTokenIssuer;
import com.aifilm.domain.auth.SocialIdTokenVerifier;
import com.aifilm.domain.auth.SocialUser;
import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAccount;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

// 소셜 로그인 흐름을 오케스트레이션한다. 트랜잭션은 걸지 않는다.
// ID토큰 검증 중 카카오,구글 공개키(JWKS)를 HTTP로 받아오는 동안 불필요하게 DB 커넥션을 잡고 있지 않게 한다.
@Service
@RequiredArgsConstructor
public class AuthService {

    private final SocialIdTokenVerifier socialIdTokenVerifier;
    private final MemberJoinService memberJoinService;
    private final AccessTokenIssuer accessTokenIssuer;
    private final RefreshTokenIssuer refreshTokenIssuer;
    private final AuthTokenProperties authTokenProperties;

    public LoginResponse login(AuthProvider provider, String idToken) {
        SocialUser socialUser = socialIdTokenVerifier.verify(provider, idToken);
        Optional<MemberAccount> joinedMemberAccount = memberJoinService.findMemberAccountBySocialAccount(provider,
                socialUser.providerUserId());

        return joinedMemberAccount
                .map(memberAccount -> issueTokens(memberAccount, false))
                .orElseGet(() -> joinAndLogin(provider, socialUser));
    }

    private LoginResponse joinAndLogin(AuthProvider provider, SocialUser socialUser) {
        MemberAccount joinedMemberAccount;

        try {
            joinedMemberAccount = memberJoinService.join(provider, socialUser);
        } catch (DataIntegrityViolationException e) {
            // 같은 소셜계정의 가입요청이 동시에 와서 늦은 요청이 UNIQUE 위반으로 실패한 경우다.
            // 다시 찾아도 없으면 다른 원인이므로 그대로 던진다.
            MemberAccount existingMemberAccount = memberJoinService.findMemberAccountBySocialAccount(
                            provider, socialUser.providerUserId())
                    .orElseThrow(() -> e);

            return issueTokens(existingMemberAccount, false);
        }

        return issueTokens(joinedMemberAccount, true);
    }

    private LoginResponse issueTokens(MemberAccount memberAccount, boolean isNewMember) {
        return new LoginResponse(
                accessTokenIssuer.issue(memberAccount.getId(), memberAccount.getRole()),
                authTokenProperties.accessTokenTtl().toSeconds(),
                refreshTokenIssuer.issue(memberAccount.getId()),
                authTokenProperties.refreshTokenTtl().toSeconds(),
                isNewMember
        );
    }
}
