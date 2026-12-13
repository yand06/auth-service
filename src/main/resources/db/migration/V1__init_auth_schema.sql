CREATE SEQUENCE IF NOT EXISTS public.employee_id_seq
    START WITH 1
    INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS public.m_role (
    role_id          BIGSERIAL PRIMARY KEY,
    role_idf         UUID         NOT NULL UNIQUE,
    role_name        VARCHAR(255) NOT NULL UNIQUE,
    role_description VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS public.m_user (
    user_id            BIGSERIAL PRIMARY KEY,
    user_idf           UUID         NOT NULL UNIQUE,
    user_username      VARCHAR(255) NOT NULL UNIQUE,
    user_phone_number  VARCHAR(255) NOT NULL UNIQUE,
    user_email         VARCHAR(255) NOT NULL UNIQUE,
    user_password_hash VARCHAR(255) NOT NULL,
    user_full_name     VARCHAR(255),
    user_role_id       BIGINT       NOT NULL REFERENCES public.m_role (role_id),
    user_status        INTEGER,
    user_created_at    TIMESTAMP,
    user_is_admin      BOOLEAN DEFAULT FALSE,
    user_employee_id   VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS public.m_user_detail (
    user_detail_id              BIGSERIAL PRIMARY KEY,
    user_detail_idf             UUID      NOT NULL UNIQUE,
    user_id                     BIGINT    NOT NULL UNIQUE REFERENCES public.m_user (user_id),
    user_avatar                 TEXT,
    user_detail_department_name VARCHAR(255),
    user_office_location        VARCHAR(255),
    user_detail_created_at      TIMESTAMP NOT NULL,
    user_detail_updated_at      TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_m_user_status ON public.m_user (user_status);
CREATE INDEX IF NOT EXISTS idx_m_user_role_id ON public.m_user (user_role_id);
