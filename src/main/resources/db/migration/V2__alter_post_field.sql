-- 요약 걸린 시간 컬럼 추가
ALTER TABLE post
ADD COLUMN summarized_duration_ms BIGINT;


ALTER TABLE post
DROP COLUMN summarized_at;