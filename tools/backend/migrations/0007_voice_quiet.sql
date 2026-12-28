-- A party keeps its voice channel while people talk in it, also past its time (docs/backend.md §7).
-- 1 once a look past that time found nobody talking; the channel closes when the next look finds the same.
ALTER TABLE voice_channels ADD COLUMN quiet INTEGER NOT NULL DEFAULT 0;
