ALTER TABLE survivor
    ADD COLUMN account_login varchar(32) NOT NULL DEFAULT 'admin' REFERENCES app_account(login),
    ADD CONSTRAINT survivor_account_id_key UNIQUE (account_login, id);

ALTER TABLE inventory_item
    ADD COLUMN account_login varchar(32) NOT NULL DEFAULT 'admin' REFERENCES app_account(login),
    DROP CONSTRAINT inventory_item_owner_id_fkey,
    ADD CONSTRAINT inventory_owner_fk FOREIGN KEY (account_login, owner_id)
        REFERENCES survivor(account_login, id) ON DELETE CASCADE;

ALTER TABLE survivor ALTER COLUMN account_login DROP DEFAULT;
ALTER TABLE inventory_item ALTER COLUMN account_login DROP DEFAULT;

CREATE INDEX inventory_account_idx ON inventory_item(account_login, id);
