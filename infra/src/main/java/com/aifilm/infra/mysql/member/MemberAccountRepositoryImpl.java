package com.aifilm.infra.mysql.member;

import com.aifilm.domain.member.MemberAccount;
import com.aifilm.domain.member.MemberAccountRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MemberAccountRepositoryImpl implements MemberAccountRepository {

    private final JpaMemberAccountRepository jpaMemberAccountRepository;

    @Override
    public MemberAccount save(MemberAccount memberAccount) {
        return jpaMemberAccountRepository.save(memberAccount);
    }

    @Override
    public Optional<MemberAccount> findById(Long id) {
        return jpaMemberAccountRepository.findById(id);
    }
}
