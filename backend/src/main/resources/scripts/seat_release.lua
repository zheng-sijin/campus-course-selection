-- 选课余量回滚（Step 4/5 补偿与退课时使用）
-- KEYS[1] : seat:tc:{teachingClassId}
-- ARGV[1] : capacity
-- 返回:
--   1  归还成功
--   0  余量已达容量上限，未归还（数据可能已漂移，需对账）
local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local remaining = tonumber(redis.call('GET', key) or '0')
if remaining < 0 then
    remaining = 0
end
if capacity and capacity > 0 and remaining >= capacity then
    return 0
end
redis.call('INCR', key)
return 1
