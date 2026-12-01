-- Google sign-in (via Firebase Auth): accounts created with Google have no password,
-- and a Google identity (Firebase uid) can be linked to a user.
ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE users ADD COLUMN firebase_uid VARCHAR(128);
ALTER TABLE users ADD CONSTRAINT uq_users_firebase_uid UNIQUE (firebase_uid);
