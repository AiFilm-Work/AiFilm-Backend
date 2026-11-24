package com.aifilm.infra.mysql.member;

import com.aifilm.domain.member.AuthProvider;
import com.aifilm.domain.member.MemberAuth;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaMemberAuthRepository extends JpaRepository<MemberAuth, Long> {
    Optional<MemberAuth> findByProviderAndProviderUserId(AuthProvider provider, String providerUserId);
}

