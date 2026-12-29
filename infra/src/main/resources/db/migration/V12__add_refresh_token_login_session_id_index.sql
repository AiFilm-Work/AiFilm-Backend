-- 재사용을 감지했을 때 같은 로그인세션의 토큰을 한꺼번에 폐기하는 UPDATE(revokeAllByLoginSessionId)용 인덱스.
-- 인덱스가 없으면 세션 하나를 폐기하려고 테이블 전체를 읽고, 읽은 행을 모두 잠가 다른 회원의 재발급과 로그아웃까지 기다리게 한다.
--
-- (login_session_id, revoked_at) 복합 인덱스는 폐기된 토큰이 많이 쌓인 긴 세션에서도 유효한 토큰만 읽어 더 빨랐기에 고려했지만,
-- revoked_at은 재발급할 때마다 바뀌므로, 복합 인덱스는 가장 잦은 쓰기인 재발급마다 인덱스 항목을 다시 써야 한다. 따라서 단일 인덱스로 둔다.

CREATE INDEX idx_refresh_token_login_session_id
    ON refresh_token (login_session_id);