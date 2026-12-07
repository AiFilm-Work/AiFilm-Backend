package com.aifilm.infra.mysql.auth;

import com.aifilm.domain.auth.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaRefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
}
