CREATE TABLE emergency_settings (
    elder_id UUID PRIMARY KEY REFERENCES elder_profiles(user_id) ON DELETE CASCADE,
    message TEXT NOT NULL CHECK (length(message) <= 320),
    address TEXT NOT NULL CHECK (length(address) <= 220)
);
