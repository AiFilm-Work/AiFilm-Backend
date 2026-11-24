package com.aifilm.infra.mysql.member;

import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAuth;
import com.aifilm.domain.member.MemberAuthRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MemberAuthRepositoryImpl implements MemberAuthRepository {

    private final JpaMemberAuthRepository jpaMemberAuthRepository;

    @Override
    public Optional<MemberAuth> findByProviderAndProviderUserId(AuthProvider provider, String providerUserId) {
        return jpaMemberAuthRepository.findByProviderAndProviderUserId(provider, providerUserId);
    }

    @Override
    public MemberAuth save(MemberAuth memberAuth) {
        return jpaMemberAuthRepository.save(memberAuth);
    }
}
