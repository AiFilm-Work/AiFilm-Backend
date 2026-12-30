-- Refresh Token이 왜 폐기됐는지 기록한다.
-- 재발급 직후 같은 RT가 다시 오면, 재발급으로 폐기된건지 보고 탈취와 구분하기 위해서 필요하다.
-- 폐기사유 별 토큰을 구분할 수 있다.("재발급" vs "로그아웃, 탈퇴, 세션RT 일괄폐기")

-- NULL을 허용하고, 폐기 시각과 사유가 함께 있어야 한다는 CHECK는 지금 걸지 않는다.
-- 이전 버전으로 롤백 시 revoked_at만 갱신하는 코드와의 호환성을 유지해야 하고, 이 migration 전에 폐기된 토큰들도 존재하기 때문이다.
-- 롤백할 일이 없어지고 사유가 없는 기존 토큰들이 정리되면, 새 migration으로 해당 CHECK를 추가한다.
ALTER TABLE refresh_token
    ADD COLUMN revoked_reason VARCHAR(20) NULL COMMENT 'ROTATED, LOGGED_OUT, WITHDRAWN, REUSE_DETECTED' AFTER revoked_at,
    ADD CONSTRAINT ck_refresh_token_revoked_reason
        CHECK (revoked_reason IN ('ROTATED', 'LOGGED_OUT', 'WITHDRAWN', 'REUSE_DETECTED'));
