# Step 1 acceptance smoke test (auth / users / menus / roles / audit logs).
# Requires: backend running on $BaseUrl, docker containers cs-mysql + cs-redis healthy.
# Usage:
#   powershell -File scripts\smoke-step1.ps1
#   powershell -File scripts\smoke-step1.ps1 -SkipCleanup
# Notes:
#   - Uses student01 for refresh/logout/lock tests; it cleans auth:fail/auth:lock keys before and after.
#   - Creates a temporary smoke user (and a temporary course) and deletes them at the end unless -SkipCleanup.
#   - Login/operation logs created by the test are intentionally kept as audit evidence.
param(
    [string]$BaseUrl = 'http://localhost:8080/api',
    [string]$MysqlContainer = 'cs-mysql',
    [string]$RedisContainer = 'cs-redis',
    [string]$MysqlDb = 'course_selection',
    [string]$MysqlUser = 'root',
    [string]$MysqlPassword = 'root123456',
    [switch]$SkipCleanup
)

$ErrorActionPreference = 'Stop'
$script:Passed = 0
$script:Failed = 0
$script:Failures = @()
$script:RefreshTokens = @()

function Section([string]$title) {
    Write-Host ''
    Write-Host "== $title =="
}

function Pass([string]$message) {
    $script:Passed++
    Write-Host "  [PASS] $message"
}

function Fail([string]$message) {
    $script:Failed++
    $script:Failures += $message
    Write-Host "  [FAIL] $message"
}

function Assert-True($condition, [string]$message) {
    if ($condition) { Pass $message } else { Fail $message }
}

function Assert-Equal($actual, $expected, [string]$message) {
    if ($actual -eq $expected) { Pass "$message (=$actual)" } else { Fail "$message (expected=$expected, actual=$actual)" }
}

function Invoke-Api {
    param(
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Path,
        [string]$Token,
        $Body,
        [hashtable]$ExtraHeaders
    )
    $uri = "$BaseUrl$Path"
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    if ($ExtraHeaders) {
        foreach ($key in $ExtraHeaders.Keys) { $headers[$key] = $ExtraHeaders[$key] }
    }
    $status = 0
    $raw = ''
    try {
        if ($null -ne $Body) {
            $json = $Body | ConvertTo-Json -Depth 10 -Compress
            $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
            $response = Invoke-WebRequest -UseBasicParsing -Uri $uri -Method $Method -Headers $headers `
                -ContentType 'application/json; charset=utf-8' -Body $bytes -TimeoutSec 30
        } else {
            $response = Invoke-WebRequest -UseBasicParsing -Uri $uri -Method $Method -Headers $headers -TimeoutSec 30
        }
        $status = [int]$response.StatusCode
        $raw = $response.Content
    } catch {
        $webResponse = $_.Exception.Response
        if ($null -eq $webResponse -and -not $_.ErrorDetails) { throw }
        if ($null -ne $webResponse) { $status = [int]$webResponse.StatusCode }
        # Windows PowerShell 5.1: the response body of a thrown Invoke-WebRequest is in ErrorDetails.Message;
        # GetResponseStream() often yields nothing. Prefer ErrorDetails, fall back to the stream.
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            $raw = [string]$_.ErrorDetails.Message
        } elseif ($null -ne $webResponse) {
            $reader = New-Object System.IO.StreamReader($webResponse.GetResponseStream(), [System.Text.Encoding]::UTF8)
            try { $raw = $reader.ReadToEnd() } finally { $reader.Close() }
        }
    }
    if ($raw -is [byte[]]) {
        $raw = [System.Text.Encoding]::UTF8.GetString($raw)
    }
    $json = $null
    if ($raw) {
        try { $json = $raw | ConvertFrom-Json } catch { $json = $null }
    }
    return [pscustomobject]@{ Status = $status; Json = $json; Raw = $raw }
}

function Docker-Exec([string]$container, [string[]]$arguments) {
    $ErrorActionPreference = 'Continue'
    $output = & docker exec $container @arguments 2>$null
    return ($output -join "`n").Trim()
}

function Redis-Del([string[]]$keys) {
    if (-not $keys -or $keys.Count -eq 0) { return }
    $null = Docker-Exec $RedisContainer (@('redis-cli', 'DEL') + $keys)
}

function Mysql-Query([string]$sql) {
    $ErrorActionPreference = 'Continue'
    # Pass the password via MYSQL_PWD to avoid mysql's stderr warning (which PowerShell 5.1 may treat as an error).
    $output = & docker exec -e "MYSQL_PWD=$MysqlPassword" $MysqlContainer mysql "-u$MysqlUser" $MysqlDb '-N' '-B' '-e' $sql 2>$null
    return ($output -join "`n").Trim()
}

function Get-MenuPaths($nodes) {
    $paths = @()
    foreach ($node in @($nodes)) {
        if ($null -eq $node) { continue }
        if ($node.path) { $paths += [string]$node.path }
        if ($node.children) { $paths += Get-MenuPaths $node.children }
    }
    return $paths
}

function Get-MenuCount($nodes) {
    $count = 0
    foreach ($node in @($nodes)) {
        if ($null -eq $node) { continue }
        $count++
        if ($node.children) { $count += Get-MenuCount $node.children }
    }
    return $count
}

function Login([string]$username, [string]$password) {
    $result = Invoke-Api -Method 'POST' -Path '/auth/login' -Body @{ username = $username; password = $password }
    if ($result.Json -and $result.Json.code -eq 0 -and $result.Json.data.refreshToken) {
        $script:RefreshTokens += [string]$result.Json.data.refreshToken
    }
    return $result
}

# ---------------------------------------------------------------- preflight
Section 'Preflight'
$health = Invoke-Api -Method 'GET' -Path '/actuator/health'
Assert-Equal $health.Json.status 'UP' 'actuator health is UP'
if ($health.Json.status -ne 'UP') {
    Write-Host 'Backend is not healthy; abort.'
    exit 1
}

Redis-Del @('auth:fail:student01', 'auth:lock:student01')
$adminLogin = Login 'admin' '123456'
Assert-Equal $adminLogin.Json.code 0 'admin login succeeds'
$adminToken = $adminLogin.Json.data.accessToken
$adminId = $adminLogin.Json.data.user.id
$studentLogin = Login 'student01' '123456'
Assert-Equal $studentLogin.Json.code 0 'student01 login succeeds'
$studentToken = $studentLogin.Json.data.accessToken

# ---------------------------------------------------------------- login + refresh shape
Section 'Login response & refresh token'
$loginData = $studentLogin.Json.data
Assert-True ($null -ne $loginData.refreshToken -and "$($loginData.refreshToken)".Length -ge 16) 'login returns refreshToken'
Assert-Equal $loginData.refreshExpiresIn 604800 'refreshExpiresIn = 604800'
Assert-Equal $loginData.expiresIn 7200 'expiresIn = 7200'
Assert-True ($null -ne $loginData.user -and $null -ne $loginData.roles) 'login returns user and roles'
$refreshKeyTtl = [int](Docker-Exec $RedisContainer @('redis-cli', 'TTL', "auth:refresh:$($loginData.refreshToken)"))
Assert-True ($refreshKeyTtl -gt 600000 -and $refreshKeyTtl -le 604800) "refresh Redis key TTL is ~7d (actual=$refreshKeyTtl)"

# ---------------------------------------------------------------- refresh rotation / replay
Section 'Refresh rotation & replay'
$firstRefresh = $loginData.refreshToken
$rotated = Invoke-Api -Method 'POST' -Path '/auth/refresh' -Body @{ refreshToken = $firstRefresh }
Assert-Equal $rotated.Json.code 0 'refresh succeeds'
Assert-Equal $rotated.Status 200 'refresh invalid-token class uses HTTP 200'
Assert-True ($null -ne $rotated.Json.data.refreshToken -and $rotated.Json.data.refreshToken -ne $firstRefresh) 'refresh rotates refreshToken'
$newAccess = $rotated.Json.data.accessToken
$newRefresh = $rotated.Json.data.refreshToken
$script:RefreshTokens += $newRefresh
$me = Invoke-Api -Method 'GET' -Path '/auth/me' -Token $newAccess
Assert-Equal $me.Json.code 0 'new access token works on /auth/me'
$oldAccessMe = Invoke-Api -Method 'GET' -Path '/auth/me' -Token $loginData.accessToken
Assert-Equal $oldAccessMe.Json.code 0 'old access token still valid after rotation (documented limitation)'
$replay = Invoke-Api -Method 'POST' -Path '/auth/refresh' -Body @{ refreshToken = $firstRefresh }
Assert-Equal $replay.Status 200 'replayed old refresh uses HTTP 200'
Assert-Equal $replay.Json.code 40100 'replayed old refresh returns 40100'
$badRefresh = Invoke-Api -Method 'POST' -Path '/auth/refresh' -Body @{ refreshToken = '00000000-0000-0000-0000-000000000000' }
Assert-Equal $badRefresh.Json.code 40100 'unknown refresh token returns 40100'

# ---------------------------------------------------------------- logout + blacklist
Section 'Logout, blacklist & refresh revocation'
$logout = Invoke-Api -Method 'POST' -Path '/auth/logout' -Token $newAccess -Body @{ refreshToken = $newRefresh }
Assert-Equal $logout.Json.code 0 'logout succeeds with refreshToken'
$afterLogoutMe = Invoke-Api -Method 'GET' -Path '/auth/me' -Token $newAccess
Assert-Equal $afterLogoutMe.Status 401 'blacklisted access token gets HTTP 401'
Assert-Equal $afterLogoutMe.Json.code 40100 'blacklisted access token code is 40100'
$refreshAfterLogout = Invoke-Api -Method 'POST' -Path '/auth/refresh' -Body @{ refreshToken = $newRefresh }
Assert-Equal $refreshAfterLogout.Json.code 40100 'revoked refresh token returns 40100'
$logoutAgain = Invoke-Api -Method 'POST' -Path '/auth/logout' -Token $newAccess
Assert-Equal $logoutAgain.Status 401 'repeat logout gets HTTP 401'
$noBodyLogin = Login 'teacher02' '123456'
$noBodyLogout = Invoke-Api -Method 'POST' -Path '/auth/logout' -Token $noBodyLogin.Json.data.accessToken
Assert-Equal $noBodyLogout.Json.code 0 'logout without request body succeeds (Content-Type omitted/form)'
$noBodyMe = Invoke-Api -Method 'GET' -Path '/auth/me' -Token $noBodyLogin.Json.data.accessToken
Assert-Equal $noBodyMe.Status 401 'access token from no-body logout gets HTTP 401'
Assert-Equal $noBodyMe.Json.code 40100 'access token from no-body logout code is 40100'
$noAuthUsers = Invoke-Api -Method 'GET' -Path '/users'
Assert-Equal $noAuthUsers.Status 401 'unauthenticated /users gets HTTP 401'
Assert-Equal $noAuthUsers.Json.code 40100 'unauthenticated /users code is 40100'

# ---------------------------------------------------------------- login lock
Section 'Login failure lock (student01)'
Redis-Del @('auth:fail:student01', 'auth:lock:student01')
$wrongCodes = @()
for ($i = 1; $i -le 5; $i++) {
    $attempt = Login 'student01' 'wrong-password'
    $wrongCodes += [int]$attempt.Json.code
}
Assert-Equal ($wrongCodes -join ',') '40101,40101,40101,40101,40101' 'first 5 wrong passwords return 40101'
$locked = Login 'student01' '123456'
Assert-Equal $locked.Json.code 40102 '6th attempt (even with correct password) returns 40102'
$lockTtl = [int](Docker-Exec $RedisContainer @('redis-cli', 'TTL', 'auth:lock:student01'))
Assert-True ($lockTtl -gt 800 -and $lockTtl -le 900) "auth:lock TTL is ~900s (actual=$lockTtl)"
$failKeyExists = Docker-Exec $RedisContainer @('redis-cli', 'EXISTS', 'auth:fail:student01')
Assert-Equal $failKeyExists '0' 'failure counter removed after lock is set'
Redis-Del @('auth:fail:student01', 'auth:lock:student01')
$recovered = Login 'student01' '123456'
Assert-Equal $recovered.Json.code 0 'login succeeds after clearing lock (simulated timeout)'
$studentToken = $recovered.Json.data.accessToken
$trimLogin = Login 'student01 ' '123456'
Assert-Equal $trimLogin.Json.code 0 'login trims trailing spaces in username'

# ---------------------------------------------------------------- menus
Section 'Menus by role'
$adminMenus = Invoke-Api -Method 'GET' -Path '/auth/menus' -Token $adminToken
$studentMenus = Invoke-Api -Method 'GET' -Path '/auth/menus' -Token $studentToken
$teacherLogin = Login 'teacher01' '123456'
$teacherMenus = Invoke-Api -Method 'GET' -Path '/auth/menus' -Token $teacherLogin.Json.data.accessToken
$adminPaths = @(Get-MenuPaths $adminMenus.Json.data)
$studentPaths = @(Get-MenuPaths $studentMenus.Json.data)
$teacherPaths = @(Get-MenuPaths $teacherMenus.Json.data)
Assert-Equal (Get-MenuCount $adminMenus.Json.data) 6 'admin menu node count = 6'
Assert-Equal (Get-MenuCount $studentMenus.Json.data) 3 'student menu node count = 3'
Assert-Equal (Get-MenuCount $teacherMenus.Json.data) 2 'teacher menu node count = 2'
Assert-True (($adminPaths -contains '/system/users') -and ($adminPaths -contains '/system/courses')) 'admin sees system menus'
Assert-True (($studentPaths -contains '/courses') -and ($studentPaths -notcontains '/system/users')) 'student sees course menu only'
Assert-True (($teacherPaths -contains '/courses') -and ($teacherPaths -notcontains '/selections')) 'teacher sees dashboard/course menus'
$menuNoAuth = Invoke-Api -Method 'GET' -Path '/auth/menus'
Assert-Equal $menuNoAuth.Status 401 'menus requires authentication'

# ---------------------------------------------------------------- permissions & queries
Section 'Roles & user permissions / queries'
$studentUsers = Invoke-Api -Method 'GET' -Path '/users' -Token $studentToken
Assert-Equal $studentUsers.Status 200 'student GET /users returns HTTP 200 (handled business denial)'
Assert-Equal $studentUsers.Json.code 40300 'student GET /users returns 40300'
$studentRoles = Invoke-Api -Method 'GET' -Path '/roles' -Token $studentToken
Assert-Equal $studentRoles.Json.code 40300 'student GET /roles returns 40300'
$roles = Invoke-Api -Method 'GET' -Path '/roles' -Token $adminToken
Assert-Equal $roles.Json.code 0 'admin GET /roles succeeds'
Assert-Equal (@($roles.Json.data).Count) 3 'there are 3 roles'
$users = Invoke-Api -Method 'GET' -Path '/users?page=1&size=10' -Token $adminToken
Assert-Equal $users.Json.code 0 'admin GET /users succeeds'
Assert-True ($users.Json.data.total -ge 4) 'admin user page total >= 4'
Assert-Equal $users.Json.data.page 1 'user page echoes page'
Assert-Equal $users.Json.data.size 10 'user page echoes size'
$filtered = Invoke-Api -Method 'GET' -Path '/users?keyword=student&role=STUDENT' -Token $adminToken
Assert-Equal $filtered.Json.code 0 'filtered user query succeeds'
Assert-True (@($filtered.Json.data.records).Count -ge 1) 'filtered user query has records'
$unknownRole = Invoke-Api -Method 'GET' -Path '/users?role=NO_SUCH_ROLE' -Token $adminToken
Assert-Equal $unknownRole.Json.code 0 'unknown role filter succeeds'
Assert-Equal $unknownRole.Json.data.total 0 'unknown role filter returns empty page'
$badPage = Invoke-Api -Method 'GET' -Path '/users?page=0' -Token $adminToken
Assert-Equal $badPage.Json.code 40000 'page=0 returns 40000'
$badSize = Invoke-Api -Method 'GET' -Path '/users?size=101' -Token $adminToken
Assert-Equal $badSize.Json.code 40000 'size=101 returns 40000'

# ---------------------------------------------------------------- create / disable users
Section 'Create user, duplicate, self-disable, status lifecycle'
$suffix = Get-Date -Format 'HHmmss'
$newUsername = "smoke$suffix"
$newPassword = 'Smoke#123456'
$newUserBody = @{
    username = $newUsername
    realName = 'Smoke User'
    userType = 'STUDENT'
    roles = @('student')
    password = $newPassword
    email = "$newUsername@example.com"
}
$created = Invoke-Api -Method 'POST' -Path '/users' -Token $adminToken -Body $newUserBody -ExtraHeaders @{ 'X-Request-Id' = "smoke-create-$suffix" }
Assert-Equal $created.Json.code 0 'admin creates user'
$newId = $created.Json.data
Assert-True ($null -ne $newId -and "$newId".Length -gt 0) "created user id returned ($newId)"
$hash = Mysql-Query "SELECT LEFT(password,4) FROM sys_user WHERE id=$newId AND deleted=0"
Assert-True ($hash -match '^\$2[aby]\$') "password stored as BCrypt (prefix=$hash)"
$idemDuplicate = Invoke-Api -Method 'POST' -Path '/users' -Token $adminToken -Body $newUserBody -ExtraHeaders @{ 'X-Request-Id' = "smoke-create-$suffix" }
Assert-Equal $idemDuplicate.Json.code 40901 'same X-Request-Id returns 40901 (idempotent)'
$duplicate = Invoke-Api -Method 'POST' -Path '/users' -Token $adminToken -Body $newUserBody
Assert-Equal $duplicate.Json.code 40103 'duplicate username returns 40103'
$badRoleBody = @{
    username = "smoke_role_$suffix"; realName = 'Bad Role'; userType = 'STUDENT'; roles = @('NO_SUCH_ROLE'); password = $newPassword
}
$badRole = Invoke-Api -Method 'POST' -Path '/users' -Token $adminToken -Body $badRoleBody
Assert-Equal $badRole.Json.code 40000 'unknown role returns 40000'
$badTypeBody = @{
    username = "smoke_type_$suffix"; realName = 'Bad Type'; userType = 'ROBOT'; roles = @('STUDENT'); password = $newPassword
}
$badType = Invoke-Api -Method 'POST' -Path '/users' -Token $adminToken -Body $badTypeBody
Assert-Equal $badType.Json.code 40000 'invalid userType returns 40000'
$newLogin = Login $newUsername $newPassword
Assert-Equal $newLogin.Json.code 0 'new user can login'
Assert-Equal ($newLogin.Json.data.roles -join ',') 'STUDENT' 'new user has STUDENT role'
$newRefresh = $newLogin.Json.data.refreshToken
$script:RefreshTokens += $newRefresh
$selfDisable = Invoke-Api -Method 'PUT' -Path "/users/$adminId/status" -Token $adminToken -Body @{ status = 0 }
Assert-Equal $selfDisable.Json.code 40104 'admin cannot disable self (40104)'
$badStatusString = Invoke-Api -Method 'PUT' -Path "/users/$newId/status" -Token $adminToken -Body @{ status = '0' }
Assert-Equal $badStatusString.Json.code 40000 'string status returns 40000'
$badStatusFloat = Invoke-Api -Method 'PUT' -Path "/users/$newId/status" -Token $adminToken -Body @{ status = 1.5 }
Assert-Equal $badStatusFloat.Json.code 40000 'float status returns 40000'
$statusUnchanged = Mysql-Query "SELECT status FROM sys_user WHERE id=$newId"
Assert-Equal $statusUnchanged '1' 'bad status payload did not change user status'
$badStatus = Invoke-Api -Method 'PUT' -Path "/users/$newId/status" -Token $adminToken -Body @{ status = 2 }
Assert-Equal $badStatus.Json.code 40000 'invalid status value returns 40000'
$missingUser = Invoke-Api -Method 'PUT' -Path '/users/999999/status' -Token $adminToken -Body @{ status = 0 }
Assert-Equal $missingUser.Json.code 40400 'unknown user returns 40400'
$disable = Invoke-Api -Method 'PUT' -Path "/users/$newId/status" -Token $adminToken -Body @{ status = 0 }
Assert-Equal $disable.Json.code 0 'disable user succeeds'
$disabledLogin = Login $newUsername $newPassword
Assert-Equal $disabledLogin.Json.code 40301 'disabled user login returns 40301'
$disabledRefresh = Invoke-Api -Method 'POST' -Path '/auth/refresh' -Body @{ refreshToken = $newRefresh }
Assert-Equal $disabledRefresh.Json.code 40301 'disabled user refresh returns 40301'
$enable = Invoke-Api -Method 'PUT' -Path "/users/$newId/status" -Token $adminToken -Body @{ status = 1 }
Assert-Equal $enable.Json.code 0 'enable user succeeds'
$enabledLogin = Login $newUsername $newPassword
Assert-Equal $enabledLogin.Json.code 0 're-enabled user can login'
$script:RefreshTokens += $enabledLogin.Json.data.refreshToken

# ---------------------------------------------------------------- operation log
Section 'Operation log & masking'
$opLog = Mysql-Query "SELECT request_body FROM sys_operation_log WHERE path='/api/users' AND success=1 ORDER BY id DESC LIMIT 1"
Assert-True ($opLog -match '\*\*\*') 'operation log masks sensitive fields with ***'
Assert-True ($opLog -notmatch [regex]::Escape($newPassword)) 'operation log does not contain plaintext password'
$opMethod = Mysql-Query "SELECT method FROM sys_operation_log WHERE path='/api/users' AND success=1 ORDER BY id DESC LIMIT 1"
Assert-True ($opMethod -match 'UserController') "operation log method is class.method ($opMethod)"
$opSuccess = Mysql-Query "SELECT success FROM sys_operation_log WHERE path='/api/users' AND success=1 ORDER BY id DESC LIMIT 1"
Assert-Equal $opSuccess '1' 'operation log records success=1'

# ---------------------------------------------------------------- course operation log
Section 'Course create still works and writes operation log'
$courseCode = "SMK$suffix"
$courseCreated = Invoke-Api -Method 'POST' -Path '/courses' -Token $adminToken -Body @{
    code = $courseCode; name = 'Smoke Course'; credit = 1.0; hours = 16
    courseType = 'ELECTIVE'; departmentId = 1; description = 'temporary smoke course'
}
Assert-Equal $courseCreated.Json.code 0 'admin creates course (Step 0 path + operation log)'
$smokeCourseId = $courseCreated.Json.data
$courseLog = Mysql-Query "SELECT request_body FROM sys_operation_log WHERE path='/api/courses' AND success=1 ORDER BY id DESC LIMIT 1"
Assert-True ($courseLog -match [regex]::Escape($courseCode)) 'course operation log captures request body'

# ---------------------------------------------------------------- login logs
Section 'Login logs'
$loginSuccessCount = Mysql-Query "SELECT COUNT(*) FROM sys_login_log WHERE username='student01' AND success=1"
$loginFailCount = Mysql-Query "SELECT COUNT(*) FROM sys_login_log WHERE username='student01' AND success=0"
Assert-True ([int]$loginSuccessCount -ge 1) "sys_login_log has success records for student01 ($loginSuccessCount)"
Assert-True ([int]$loginFailCount -ge 1) "sys_login_log has failure records for student01 ($loginFailCount)"

# ---------------------------------------------------------------- cleanup
Section 'Cleanup'
if (-not $SkipCleanup) {
    if ($newId) {
        $null = Mysql-Query "DELETE FROM sys_user_role WHERE user_id=$newId"
        $null = Mysql-Query "DELETE FROM sys_user WHERE id=$newId"
        Pass "temporary user $newUsername removed from DB"
    }
    if ($smokeCourseId) {
        $null = Mysql-Query "DELETE FROM course WHERE id=$smokeCourseId"
        Pass "temporary course $courseCode removed from DB"
    }
    if ($script:RefreshTokens.Count -gt 0) {
        Redis-Del @($script:RefreshTokens | ForEach-Object { "auth:refresh:$_" })
        Pass 'temporary refresh keys removed from Redis'
    }
    Redis-Del @('auth:fail:student01', 'auth:lock:student01')
} else {
    Write-Host "  [SKIP] cleanup skipped; temporary user=$newUsername id=$newId"
}

# ---------------------------------------------------------------- summary
Write-Host ''
Write-Host "RESULT: passed=$($script:Passed) failed=$($script:Failed)"
if ($script:Failed -gt 0) {
    Write-Host 'Failures:'
    foreach ($failure in $script:Failures) { Write-Host "  - $failure" }
    exit 1
}
Write-Host 'Step 1 smoke test: ALL PASSED'
