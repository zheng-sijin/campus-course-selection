-- 选课余量预扣减（Step 4 使用）
-- KEYS[1] : seat:tc:{teachingClassId}
-- ARGV[1] : capacity（教学班容量，用于校验缓存值是否越界）
-- 返回:
--   1  预扣成功
--   0  余量不足（名额已满）
--  -1  未预热（缓存中不存在该 key）
--  -2  数据异常（余量为负数或超过容量，需要触发对账）
local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local remaining = redis.call('GET', key)
if not remaining then
    return -1
end
remaining = tonumber(remaining)
if remaining < 0 or (capacity and capacity > 0 and remaining > capacity) then
    return -2
end
if remaining <= 0 then
    return 0
end
redis.call('DECR', key)
return 1
