ALTER TABLE app_versions DROP CONSTRAINT IF EXISTS app_versions_scan_status_check;
ALTER TABLE app_versions ADD CONSTRAINT app_versions_scan_status_check
  CHECK (scan_status IN ('queued','processing','clean','detected','unavailable','error'));
