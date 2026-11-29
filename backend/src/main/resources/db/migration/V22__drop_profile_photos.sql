-- Profile photos are out of the P2 scope (roadmap): every profile shows the initial placeholder.
ALTER TABLE profiles DROP COLUMN avatar_key; -- also drops profiles_avatar_key_format
DROP TABLE stored_objects;
