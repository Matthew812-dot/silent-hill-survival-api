ALTER TABLE inventory_item
    ADD COLUMN owner_id integer REFERENCES survivor(id) ON DELETE CASCADE;

CREATE INDEX inventory_item_owner_idx ON inventory_item(owner_id);
