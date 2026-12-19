CREATE TABLE app_account (
    login varchar(32) PRIMARY KEY CHECK (login ~ '^[a-z0-9_]{3,32}$'),
    password_hash text,
    role text NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    CHECK (password_hash IS NOT NULL OR login = 'admin')
);

INSERT INTO app_account(login, role) VALUES ('admin', 'ADMIN');
