package com.aifilm.infra.mysql.member;

import com.aifilm.domain.member.MemberAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaMemberAccountRepository extends JpaRepository<MemberAccount, Long> {
}

