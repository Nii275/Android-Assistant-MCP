param([string]$Url="http://127.0.0.1:8765/mcp")
$ErrorActionPreference="Stop"
$t=$env:WECHAT_MCP_TOKEN
if(!$t){$t=[Environment]::GetEnvironmentVariable('WECHAT_MCP_TOKEN','User')}
if(!$t){throw 'Missing WECHAT_MCP_TOKEN'}
$h=@{Authorization="Bearer $t";Accept="application/json, text/event-stream"}
function rpc($body){Invoke-RestMethod -Uri $Url -Headers $h -Method Post -ContentType application/json -Body $body -TimeoutSec 8}
(rpc '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}').result.serverInfo | ConvertTo-Json
rpc '{"jsonrpc":"2.0","method":"notifications/initialized"}'
$names=(rpc '{"jsonrpc":"2.0","id":2,"method":"tools/list"}').result.tools.name
$names.Count
$names -join ' '
foreach($name in 'wechat_open_chat','alarm_create','timer_create','phone_call','device_status','calendar_list','weather_forecast','navigation_route'){if($names -notcontains $name){throw $name}}
(rpc '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"device_status","arguments":{}}}').result.content.text
foreach($name in 'wechat_open_chat','alarm_create','timer_create','phone_call'){
 $r=rpc ('{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"'+$name+'","arguments":{}}}')
 if(!$r.result.isError){throw "Expected rejection: $name"}
 "Missing input rejected: $name"
}
