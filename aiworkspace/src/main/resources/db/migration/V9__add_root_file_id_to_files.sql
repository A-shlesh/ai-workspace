ALTER TABLE files ADD COLUMN root_file_id UUID;

WITH RECURSIVE file_roots AS (
    SELECT id AS file_id, id AS root_id FROM files WHERE parent_file_id IS NULL
    UNION ALL
    SELECT f.id, fr.root_id FROM files f JOIN file_roots fr ON f.parent_file_id = fr.file_id
)
UPDATE files SET root_file_id = file_roots.root_id
FROM file_roots WHERE files.id = file_roots.file_id;

ALTER TABLE files ALTER COLUMN root_file_id SET NOT NULL;
CREATE INDEX idx_files_root_file_id ON files (root_file_id);