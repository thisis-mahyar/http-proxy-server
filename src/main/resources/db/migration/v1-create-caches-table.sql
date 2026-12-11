-- The URL is unique for each cached resource, so a separate id column is unnecessary

-- content stores the complete raw HTTP response (headers + body) as binary data
-- BLOB preserves both text resources (HTML, CSS, JS) and binary resources
-- (PNG, JPG, fonts, etc.) without modification.

CREATE TABLE IF NOT EXISTS caches
(
    url     TEXT PRIMARY KEY,
    content BLOB NOT NULL
);
