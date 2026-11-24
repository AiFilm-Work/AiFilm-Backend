-- 소셜 로그인 회원(member_account)과 로그인 수단(member_auth) 테이블.

-- member_account
-- 1. email은 만들지 않았다. 지금은 카카오/구글 로그인만 지원하고, 두 곳에서 이메일을 받지 않는다.
--    이후 필요 시 이메일 로그인을 붙일 때 NULL 허용 컬럼으로 추가한다.
-- 2. nickname에 UNIQUE를 걸었다.

-- member_auth
-- 1. (provider, provider_user_id)에 UNIQUE를 걸었다.
--    소셜 계정 하나가 회원 두 명에 연결되면 안 되고, 첫 로그인 요청이 동시에 두 번 와도 한 건만 저장되게 DB에서 막는다.
-- 2. member_id에 member_account FK를 걸었다.


CREATE TABLE member_account
(
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    nickname          VARCHAR(50)   NOT NULL,
    profile_image_url VARCHAR(2048) NULL,
    role              VARCHAR(20)   NOT NULL DEFAULT 'MEMBER' COMMENT 'MEMBER, ADMIN',
    status            VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE, WITHDRAWN',
    withdrawn_at      DATETIME(6)   NULL,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_member_account PRIMARY KEY (id),
    CONSTRAINT uk_member_account_nickname UNIQUE (nickname),
    CONSTRAINT ck_member_account_role CHECK (role IN ('MEMBER', 'ADMIN')),
    CONSTRAINT ck_member_account_status CHECK (status IN ('ACTIVE', 'WITHDRAWN'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE member_auth
(
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    member_id        BIGINT       NOT NULL,
    provider         VARCHAR(20)  NOT NULL COMMENT 'KAKAO, GOOGLE',
    provider_user_id VARCHAR(255) NOT NULL COMMENT 'ID 토큰의 sub',
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_member_auth PRIMARY KEY (id),
    CONSTRAINT uk_member_auth_provider_user_id UNIQUE (provider, provider_user_id),
    CONSTRAINT fk_member_auth_member_account FOREIGN KEY (member_id) REFERENCES member_account (id),
    CONSTRAINT ck_member_auth_provider CHECK (provider IN ('KAKAO', 'GOOGLE'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;