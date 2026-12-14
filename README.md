# 安卓智能助手 0.5 ｜ Android 11+ 测试版
Android 11+，包名 phone.mcp。请将 WECHAT_MCP_TOKEN 仅保存在可信客户端本地。

## v0.5 日期时间
5 项只读接口，沿用 Bearer 认证，不需要通知确认或额外权限。取手机系统时间、时区，不自动联网校时。
- datetime_now {}：日期、星期、时间、UTC 偏移、Unix 毫秒。
- datetime_tomorrow {}：手机当地下一自然日。
- datetime_offset {"days":-7,"date":"2026-12-14"}：整数天数 ±365000；省略日期则以今天为准。
- datetime_weekday {"date":"2026-12-15"}：星期中文名和 ISO 序号，周一为 1。
- datetime_lunar {"date":"2026-02-17"}：按指定公历年月日以中国标准时间正午换算，使用 Android ICU，含闰月、干支、生肖。支持 1901–2099。
日期统一 YYYY-MM-DD，后两项可省略日期。运行 ./datecheck.ps1 验证 5 个接口。
## v0.4 新增工具（每项都需要点按通知确认）
- calendar_list(date,days?,keyword?)：YYYY-MM-DD 起 1–31 天，按标题筛选，最多100条。先在助手中允许查询日历。跨时区全天事件请核对系统日历，结束日期不包含当天。
- calendar_open(date) 打开指定日期。calendar_create(title,start,end,location?,notes?) 用手机本地时间如 2026-12-20T09:30；calendar_edit(event_id) 使用查询返回的字符串 ID。编辑和新建均需在系统日历中保存，不请求直接写入权限。
- weather_search(city) 查询城市候选；weather_current、weather_forecast 传 city 或 latitude、longitude 两个十进制字符串，预报可附 days 整数 1–7（默认3）。同名城市先选候选再查。天气来源 Open-Meteo https://open-meteo.com/ ，地名数据 GeoNames，天气码采用 WMO。网络可用性及服务条款以提供方为准，商业部署须另核对授权。
- navigation_search(destination,provider?) 默认 system，navigation_route(destination,origin?,mode?,provider?) 默认 amap（高德客户端），也可指定 baidu、google。mode 支持 driving、walking、transit；bicycling 只支持 google。地图接收地点信息，可能使用浏览器打开，定位由第三方应用处理。起终点选择、保存和实际开始导航需自行核实。
- 示例：weather_forecast {"latitude":"24.48","longitude":"118.09","days":3}；navigation_route {"destination":"厦门北站","provider":"baidu","mode":"transit"}。
- 本版只在 MCP 工具中提供天气和路线调用，助手主页不是独立天气或地图客户端。未做实际联网、日程读写和外部地图验收。
## 首次运行
1. 在手机打开安卓智能助手，授权通知。默认监听 127.0.0.1，点启动 MCP 服务。按需授权精确闹钟、通讯录、微信无障碍。请在系统允许通知；全屏提醒和电池限制按机型配置。未正式验收前不要作为唯一闹钟。测试机之外不要设为默认电话应用。
2. USB: adb forward tcp:8765 tcp:8765；无线调试可先 adb pair 和 adb connect 后同样转发。跨网需自行建立 VPN 并在助手填写本机 VPN IPv4，限制 VPN 访问名单。不支持明文公网或普通 WiFi 监听。关闭转发 adb forward --remove tcp:8765。
3. PowerShell 7 执行 ./check.ps1，客户端使用 http://127.0.0.1:8765/mcp ，Bearer token 来自环境变量 WECHAT_MCP_TOKEN。无状态 POST JSON，需 Content-Length。工具串行执行；建议超时 120 秒，失败先检查手机，不自动重试。
4. Codex config.toml：

    [mcp_servers.assistant]
    url = "http://127.0.0.1:8765/mcp"
    bearer_token_env_var = "WECHAT_MCP_TOKEN"
    tool_timeout_sec = 120

## 工具索引（源码 65 项，实际可用性取决于设备）
- device_status：硬件、权限、时区、默认电话状态。无需二次确认。其他非微信操作需在通知栏点按并确认，45 秒超时；微信使用无障碍确认，30 秒超时。
- wechat_ 前缀：open、search_contact、open_chat、send_message、send_image、send_file、read_messages、list_chats、get_unread、send_group_message、voice_call、video_call、answer_call、hangup_call、get_call_status、inspect_ui。先到微信主页再用 open_chat(contact) 搜索唯一名称，手核身份。通话从已核对的聊天或资料页开始。消息参数 contact/message；图片文件需授权 uri 并手选接收人。仅读取可见线索，点击不代表送达或接通。
- phone_ 前缀：dial(number)、call(number,sim?)、call_contact(contact,sim?)、get_call_status、answer、reject、hangup、mute、unmute、speaker_on、speaker_off、hold、resume、send_dtmf(digit)。contacts_search(contact) 最多20条。sim_list 的账户序号为字符串，并非固定物理卡槽编号。实际拨号另需确认号码。通话控制仅适用于唯一受管电话，须在有蜂窝通话的测试机上设置实验性默认拨号器。请保留原系统电话应用，测试后在设置→默认应用→电话中恢复。无蜂窝设备会拒绝 phone_ 调用。
- alarm_create(time,date?,repeat?,label?,voice?,holidays?,workdays?,phone?,wechat?)、alarm_update(id,其余参数可选)、alarm_list、alarm_get_next、alarm_get(id)、alarm_skip_next(id)、alarm_enable(id)、alarm_disable(id)、alarm_stop(id)、alarm_snooze(id)、alarm_delete(id)。alarm_list 包含倒计时。at 是 Unix 毫秒。可选 phone 或 wechat 仅创建响铃时手动打开拨号盘或微信的入口，不自动呼叫。
- timer_create(seconds,label?,voice?)、timer_list、timer_pause(id)、timer_resume(id)、timer_cancel(id)。system_alarm_create(time,label?)、system_timer_create(seconds,label?) 转交系统应用，需前台核实，不能管理系统已有闹钟。
- 手机本地时间 HH:mm，repeat 取 once/daily/weekly/workday/weekend，weekly 需 date 起始日 YYYY-MM-DD。工作日默认周一至五，holidays 和 workdays 为逗号分隔的日期例外，未内置官方调休数据。最多100条，稍后提醒5分钟，响铃最多3分钟，同时触发仅最后一项持续响铃。开机解锁后重新调度，不保证关机、强停、撤销权限或系统杀后台后的提醒。
- 示例参数：{"time":"07:30","repeat":"workday","label":"起床","voice":true}；{"seconds":1200,"label":"关火"}。没有预设任何实际任务。

## 构建与回退
Windows PowerShell 7，按 build.ps1 调整 JDK21、Android SDK36 路径。WECHAT_TEST_KEY 可指定旧测试密钥库，未提供则生成临时签名，不能覆盖升级。私钥不随源码分发。

未包含完整任务中心、联系人写入、通话记录、白名单免确认、云同步和完整节假日数据。默认拨号器界面为实验原型，不能作为日用拨号器。


