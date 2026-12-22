-- 令牌桶限流（Step 7 使用）
-- KEYS[1] : rate:limit:{key}
-- ARGV[1] : capacity   桶容量
-- ARGV[2] : rate       每秒补充令牌数
-- ARGV[3] : now        当前毫秒时间戳（由应用传入，避免各实例时钟差异以外的额外调用）
-- ARGV[4] : ttlSeconds key 过期时间
-- 返回: 1 放行 / 0 拒绝
local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local ttl = tonumber(ARGV[4])

local data = redis.call('HMGET', key, 'tokens', 'timestamp')
local tokens = tonumber(data[1])
local last = tonumber(data[2])
if tokens == nil then
    tokens = capacity
    last = now
end

local deltaSeconds = math.max(0, (now - last) / 1000)
tokens = math.min(capacity, tokens + deltaSeconds * rate)

local allowed = 0
if tokens >= 1 then
    tokens = tokens - 1
    allowed = 1
end

redis.call('HMSET', key, 'tokens', tokens, 'timestamp', now)
redis.call('EXPIRE', key, ttl)
return allowed
