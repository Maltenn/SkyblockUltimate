-- The privacy export reads one player's grants from the admin log. Without an index every export
-- would read the whole log.
CREATE INDEX audit_log_target ON audit_log (target, id);
