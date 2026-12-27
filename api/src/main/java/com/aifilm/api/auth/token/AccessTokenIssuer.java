package com.aifilm.api.auth.token;

import com.aifilm.domain.member.MemberRole;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    public static final String ROLE_CLAIM = "role";

    private final JwtEncoder accessTokenEncoder;
    private final AuthTokenProperties authTokenProperties;
    private final Clock clock;

    public String issue(Long memberId, MemberRole memberRole) {
        Instant now = clock.instant();

        // 닉네임 같은 정보는 넣지 않는다. 바뀔 수 있고, JWT 내용은 누구나 디코딩해 볼 수 있다
        JwtClaimsSet claimsSet = JwtClaimsSet.builder()
                .subject(String.valueOf(memberId))
                .claim(ROLE_CLAIM, memberRole.name())
                .issuedAt(now)
                .expiresAt(now.plus(authTokenProperties.accessTokenTtl()))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return accessTokenEncoder.encode(JwtEncoderParameters.from(header, claimsSet)).getTokenValue();
    }
}
