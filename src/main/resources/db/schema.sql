CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    login TEXT COLLATE BINARY NOT NULL UNIQUE CHECK (length(login) > 0),
    referral_code TEXT NOT NULL UNIQUE
        CHECK (length(referral_code) = 8 AND referral_code NOT GLOB '*[^A-Z0-9]*'),
    inviter_id INTEGER REFERENCES users(id),
    CHECK (inviter_id IS NULL OR inviter_id <> id)
);

CREATE TABLE IF NOT EXISTS friend_requests (
    id INTEGER PRIMARY KEY CHECK (id > 0),
    sender_id INTEGER NOT NULL REFERENCES users(id),
    recipient_id INTEGER NOT NULL REFERENCES users(id),
    status TEXT NOT NULL CHECK (status IN ('pending', 'accepted', 'rejected')),
    CHECK (sender_id <> recipient_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS friend_requests_one_pending_per_pair
    ON friend_requests (min(sender_id, recipient_id), max(sender_id, recipient_id))
    WHERE status = 'pending';

CREATE TABLE IF NOT EXISTS friendships (
    user_low_id INTEGER NOT NULL REFERENCES users(id),
    user_high_id INTEGER NOT NULL REFERENCES users(id),
    PRIMARY KEY (user_low_id, user_high_id),
    CHECK (user_low_id < user_high_id)
);
