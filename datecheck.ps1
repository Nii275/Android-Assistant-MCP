$ErrorActionPreference='Stop'
$token=[Environment]::GetEnvironmentVariable('WECHAT_MCP_TOKEN','User')
if(!$token){$token=$env:WECHAT_MCP_TOKEN}
if(!$token){throw "Missing token"}
function req($method,$params){
 $body=@{jsonrpc='2.0';id=(Get-Random);method=$method;params=$params}|ConvertTo-Json -Compress -Depth 6
 $r=Invoke-RestMethod http://127.0.0.1:8765/mcp -Method Post -ContentType application/json -Headers @{Authorization="Bearer $token"} -Body $body -TimeoutSec 8
 if($r.error){throw $r.error.message}
 return $r.result
}
function dt($name,$a){
 $r=req 'tools/call' @{name="datetime_$name";arguments=$a}
 if($r.isError){throw $r.content.text}
 $r.content.text|ConvertFrom-Json
}
(req initialize @{protocolVersion='2025-06-18';capabilities=@{};clientInfo=@{name='dates';version='1'}}).serverInfo|ConvertTo-Json -Compress
$names=(req 'tools/list' @{}).tools.name
"tools: "+$names.Count
if($names.Count -ne 65){throw "Unexpected tools"}
$now=dt now @{}
$next=dt tomorrow @{}
$offset=dt offset @{days=-1;date='2024-03-01'}
$weekday=dt weekday @{date='2026-12-14'}
$lunar=dt lunar @{}
$now,$next,$offset,$weekday,$lunar|%{$_|ConvertTo-Json -Compress}
if(([datetime]::Parse($now.date)).AddDays(1).ToString('yyyy-MM-dd') -ne $next.date -or $offset.date -ne '2024-02-29' -or $weekday.iso_weekday -ne 1){throw 'Date mismatch'}
$year=dt lunar @{date='2026-02-17'}
$leap=dt lunar @{date='2025-07-25'}
$year,$leap|%{$_|ConvertTo-Json -Compress}
if($year.lunar_month -ne 1 -or $year.lunar_day -ne 1 -or !$leap.leap_month -or $leap.lunar_month -ne 6){throw 'Lunar mismatch'}
if(!(req 'tools/call' @{name='datetime_weekday';arguments=@{date='2026-02-29'}}).isError){throw 'Invalid date accepted'}
'PASS'
