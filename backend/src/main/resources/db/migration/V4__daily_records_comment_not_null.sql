-- 하루 한마디는 필수다(민수 결정). 비어 있는 행은 없지만 혹시 있으면 빈 문자열로 채운 뒤 막는다
UPDATE daily_records SET comment = '' WHERE comment IS NULL;

ALTER TABLE daily_records ALTER COLUMN comment SET NOT NULL;
