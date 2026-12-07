-- 로그인 한 번(기기 하나)마다 발급하는 Refresh Token.
-- 1. 원문이 아니라 SHA-256 해시(token_hash)만 저장한다. DB가 유출돼도 원문을 몰라 토큰으로 쓸 수 없다.
--    재발급/로그아웃 때 해시로 한 행을 찾으므로 token_hash에 UNIQUE를 걸었다.
-- 2. login_session_id는 로그인 한 번에서 재발급으로 이어진 토큰 묶음이다. 재사용을 감지하면 같은 묶음을 한 번에 폐기한다.
--    login_session_id 인덱스는 재사용 감지를 만드는 이슈에서 실행 계획으로 확인한 뒤 추가한다.
-- 3. 폐기된 행도 재사용 감지에 쓰므로 바로 지우지 않는다. 만료된 행은 나중에 Worker 배치로 정리한다.
-- 4. updated_at은 두지 않았다. 발급 뒤 바뀌는 값은 폐기 시각뿐이고, revoked_at이 그 시각이다.
CREATE TABLE refresh_token
(
    id               BIGINT      NOT NULL AUTO_INCREMENT,
    member_id        BIGINT      NOT NULL,
    token_hash       VARCHAR(64) NOT NULL COMMENT 'Refresh Token 원문의 SHA-256 해시(16진수 64자)',
    login_session_id VARCHAR(36) NOT NULL COMMENT '로그인 한 번에서 재발급으로 이어진 토큰 묶음(UUID)',
    expires_at       DATETIME(6) NOT NULL,
    revoked_at       DATETIME(6) NULL COMMENT '재발급/로그아웃/탈퇴로 폐기된 시각',
    created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_refresh_token PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_member_account FOREIGN KEY (member_id) REFERENCES member_account (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
