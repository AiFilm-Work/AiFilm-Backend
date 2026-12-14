package com.aifilm.domain.member;

import java.util.Optional;

public interface MemberAccountRepository {

    MemberAccount save(MemberAccount memberAccount);

    Optional<MemberAccount> findById(Long id);
}
