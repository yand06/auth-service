ALTER TABLE public.m_user
    ADD COLUMN user_must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
