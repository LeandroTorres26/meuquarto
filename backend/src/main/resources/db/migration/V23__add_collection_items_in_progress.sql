-- "Agora" shows the present tense only for work in progress (BR-06): the flag follows the latest synced activity.
ALTER TABLE collection_items ADD COLUMN in_progress BOOLEAN NOT NULL DEFAULT FALSE;
