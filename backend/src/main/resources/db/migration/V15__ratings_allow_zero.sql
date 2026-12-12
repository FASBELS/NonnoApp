ALTER TABLE ratings DROP CONSTRAINT IF EXISTS ratings_score_check;
ALTER TABLE ratings ADD CONSTRAINT ratings_score_check CHECK (score BETWEEN 0 AND 5);
