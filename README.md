# 米游社手表版（MiyousheWatch）

一个面向小屏 / 低配置 Android 手表的第三方米游社客户端。原生 Java + Android 框架，二维码解码使用内置 ZXing core，不需要额外安装扫码应用；APK 约 610 KB，不含任何 `.so`，可直接在 armeabi-v7a（armv7a）及兼容设备上安装。

- 安装包：`build/MiyousheWatch-armv7a.apk`
- 包名：`com.miyoushe.watch`
- minSdk 19 / targetSdk 33
- 版本 2.1.46（versionCode 69）
- APK 644,840 字节，SHA-256 `912ee02c09d4f5d35c1bccdb810c3d052e23249c0f5aa853074af22227090b37`
- 已签名（签名证书不入库，仅供侧载测试）

## 2.1.46 可删除已下载字体 / 语言包

- 在线字体页新增「删除已下载字体」，删除后立即恢复系统默认字体。
- 在线语言包卡片新增「删除语言包」；删除非当前语言只释放空间。
- 删除当前语言包会自动切回简体中文并重启，避免界面停留在缺失语言包状态。

## 2.1.45 多语言支持

- 「我的」设置新增语言入口，内置简体中文，另提供繁體中文、English、日本語、한국어。
- 语言包不预置在 APK，按需下载；豆包源与 GitHub 源内容一致，下载校验文件大小和 SHA-256，失败不会覆盖当前语言。
- 下载完成后立即切换并重建界面；切回简体中文无需下载。
- 语言包文件位于 `language/`，采用 JSON 文案映射，动态状态文本按前缀规则翻译。

## 2.1.44 修复一些小问题

- 修复一些小问题。

## 2.1.43 发现页工具入口改为图标

- “签到工具”的字母 V 改为日历勾选矢量图标。
- “游戏中心”的字母 G 改为游戏手柄矢量图标。
- 图标沿用 34dp 圆角描边底，自动跟随主题强调色。

## 2.1.42 帖子正文链接可点击

- 帖子正文中的 HTML `<a>` 链接和裸 `http(s)` URL 都可点击，并显示强调色下划线。
- 站内米游社 / 米哈游链接直接在内置 WebView 打开，保留登录态。
- 站外链接沿用 2.1.39 的确认框：浏览器打开 / 应用内打开 / 取消。
- 非 HTTP 链接（如 `mailto:`）交给系统对应应用处理，无法打开时给出提示。

## 2.1.41 「我的帖子」支持直接删帖

- 本人主页「发布」合并流中的论坛帖子增加「删除本帖」操作，其他用户主页和收藏列表不显示删除入口。
- 删除前弹出二次确认，提示帖子及其评论会从米游社移除且不可恢复。
- 删除成功后自动刷新当前列表；失败时保留原列表并显示接口错误。
- 转发动态仍以引用卡片展示，点击原帖；动态删除接口未在本版接入。

## 2.1.40 「我的帖子」改为帖子 + 动态合并流

- 「我的帖子」改用 `/painter/api/user_instant/list`，同时返回论坛帖子和动态，转发帖子不再遗漏。
- 合并流中转发动态显示“转发帖子”标识，并渲染原帖标题、作者、摘要和封面引用卡片。
- 点击转发动态进入原帖详情；普通动态暂显示“动态详情暂未支持”提示。
- 用户主页第一个页签由“帖子”调整为“发布”，接口不可用时自动回退到原 `/post/wapi/userPost`。
- 保留分页加载，使用接口返回的 `next_offset` 继续翻页。

## 2.1.39 外链浏览器确认

- 所有跳转站外网页的入口统一弹出确认框，提供「浏览器打开」「应用内打开」「取消」三个选项。
- 米游社、米哈游、HoYoLab 及其子域名视为站内页面，不弹窗，保持原有 WebView 登录态。
- 内置网页中继续点击站外链接时同样先询问，避免直接困在 WebView 或静默跳出应用。
- 覆盖 GitHub 项目、问题反馈、官方验证页以及网页内后续外链跳转。

## 2.1.38 新增学习强国字体

- 在线字体库新增「学习强国」，显示名为方正特雅宋强国版 GBK。
- 完整版 9,328,664 字节，保留原字体全部字符；压缩版 2,690,888 字节，按 GB2312 常用字、ASCII 和常用标点做子集。
- 两个版本均已上传豆包和 GitHub，保留豆包源 / GitHub 源双源下载，分别校验大小与 SHA-256。
- 在线字体库由 8 款增加到 9 款。

## 2.1.37 GitHub 用户名迁移

- GitHub 用户名由 `Winnie8964` 更新为 `honkainexusanima`，仓库地址同步为 `honkainexusanima/MiyousheWatch-update`。
- 检查更新的 GitHub Contents API 与 raw 回退地址、问题反馈入口、关于页项目主页、在线字体 GitHub 直链全部切到新用户名。
- 新用户名下的 `update.json` 与字体 raw 直链已实测可访问。

## 2.1.36 字体压缩版 / 完整版

- 在线字体库新增「字体版本」切换：压缩版、完整版。
- 压缩版使用 `pyftsubset` 按 GB2312 常用字 + ASCII + 常用标点做子集，保留原字体风格，体积明显更小；完整版保留原字体全部字符。
- 8 款字体均提供两种版本，各自都有豆包源和 GitHub 源，下载后直接应用。
- 压缩版与完整版分别校验文件大小和 SHA-256；切换版本只影响后续下载，不覆盖当前字体。
- GitHub 仓库新增 `fonts/compressed/` 目录；完整版仍在 `fonts/`。

## 2.1.35 在线字体库与双源下载

- 字体不预置于 APK；「我的 → 字体 → 在线字体库」提供 8 款字体按需下载，APK 体积基本不变。
- 每款字体提供「豆包源」和「GitHub 源」两个按钮，点击后直接下载并立即应用；无需先保存到文件管理器。
- 字体文件同步到 `honkainexusanima/MiyousheWatch-update` 仓库的 `fonts/` 目录，GitHub 侧使用 `raw.githubusercontent.com` 直链。
- 下载过程校验文件大小和 SHA-256，校验失败不会覆盖当前字体；下载中显示百分比进度。
- 字体仍写入应用私有目录 `font/custom.ttf`，导入、备份恢复、全局应用逻辑保持不变。

## 2.1.34 关于页 GitHub 项目入口

- 「我的 → 关于」新增「GitHub 项目主页」菜单项，点击在内置浏览器打开 `honkainexusanima/MiyousheWatch-update`。
- 关于弹窗新增「GitHub 项目」按钮，并显示项目主页地址；问题反馈入口仍保留在关于分组。
- 只增加导航入口，不改账号、签到、帖子等业务逻辑。

## 2.1.33 清理失效网页链接

- 逐个检测应用内静态网页入口：`webstatic.mihoyo.com/bbs/event/signin-sr/index.html`、`signin-bh3/index.html` 已返回 404，从「官方验证页」兜底列表删除。
- 绝区零旧地址 `signin-zzz/index.html` 同样 404，改为当前有效的 `act.miyoushe.com/bbs/event/signin/zzz/index.html`。
- 保留有效的米游社社区、原神、未定事件簿入口；内置签到接口不受影响，删除的只是失效的网页兜底项。

## 2.1.32 帖子点赞修复

- 取消点赞：接口只改 `is_upvote=false` 时服务端返回 `retcode=0` 但状态仍是已赞；现在同时提交 `is_cancel=true`，实测点赞数 9666→9665、`attitude` 1→0。
- 已赞状态回显：帖子详情用 `self_operation.attitude`（0/1）表示是否已赞，原代码只读 `is_upvote/is_liked`，重新进入详情永远显示未赞；现在优先读 `attitude`，并回退 `upvote_type`。
- 涉及文件：`Api.java`；帖子点赞、取消点赞与重新打开详情后的按钮状态统一修复。

## 2.1.31 问题反馈入口与每日维护

- 「我的 → 关于」新增「问题反馈 / 功能建议」，点击进入反馈页；关于弹窗也增加「问题反馈」按钮。
- 反馈页展示 GitHub Issue 表单二维码，手机扫码后填写；手表端提供「复制反馈链接」「复制环境信息」「在手表浏览器打开」「查看已提交的问题」。
- 环境信息自动带 App 版本、Android/API、设备型号和 ABI，方便定位问题；页面明确提示不要填写 Cookie、密码、手机号等隐私信息。
- 反馈落到公开仓库 `honkainexusanima/MiyousheWatch-update` 的 Issues；仓库已添加 `.github/ISSUE_TEMPLATE/bug_report.yml` 表单，包含反馈类型、问题描述、复现步骤、版本和设备等字段。
- 已创建每天 04:00（Asia/Shanghai）的「每日反馈维护」任务：读取前一天新反馈，低风险且可复现的代码问题直接修复、构建并发版，高风险或信息不足的只在 Issue 追问，不自动改代码。

## 2.1.30 楼中楼闪退修复

- 根因：`subReplyCard()` 用 `names.get(s.rUid)` 查“回复 @谁”，当被回复用户不在当前页作者列表、或 `r_uid` 为空时返回 `null`，随后直接调用 `target.isEmpty()` 触发 `NullPointerException`，展开楼中楼时闪退。
- 修复：`target` 为 `null` 时统一转空串，再判断是否显示“回复 @某人”；正常楼中楼展示与点赞逻辑不变。
- 涉及文件：`PostDetailActivity.java`。

## 2.1.29 评论点赞（含楼中楼）

- 主楼评论操作栏新增「♥ 赞 / ♥ 已赞」按钮，显示服务端 `like_num`；再点一次取消点赞，计数同步增减。
- 楼中楼每条回复也带同款点赞按钮，展开后可直接点赞/取消，主楼与楼中楼共用同一套接口。
- 接口：`POST /apihub/sapi/upvoteReply`，请求体 `post_id`、`reply_id`、`is_cancel`；已用测试账号实测点赞、取消均返回 `retcode=0`，并验证 `like_num` 从 566→567、状态从 `reply_vote_attitude=0`→`1`。
- 读取评论时解析 `stat.like_num` 与 `self_operation.reply_vote_attitude`，刷新页面后仍能还原已赞状态。
- 未登录会提示并跳转登录；请求期间按钮禁用，失败保留原状态并提示服务端消息。

## 2.1.28 官方引用式「转发帖子」

- 「转发到米游社」不再把标题+链接交给 `ACTION_SEND` 做文本分享，而是直接调用官方动态发布接口 `/instant/api/instant` 创建一条 `forward_type=1` 的引用转发。
- 发布结果为官方同款灰底引用卡片：自动带原帖作者、来源版块、标题、正文和图片，卡片上方标记「转发帖子」；正文不带额外文字。
- 请求体使用 `forward_id=原帖 ID`、`forward_show_instant_id_list=[]`、`forward_type=1`，返回 `instant_id`；转发前有确认弹窗，未登录会提示先登录。
- 「转发/分享到其他应用」和「复制帖子链接」保持原样。

## 2.1.27 本地缓存与下载页签

- 导航新增「本地」页签，页面标题为「本地缓存与下载」；「我的 → 本地缓存与下载」也可直接进入。
- 分类筛选：全部 / 视频 / 图片 / 帖子 / 评论 / 下载。
- 汇总已保存的文件数与占用大小，显示保存目录；文件卡片显示类型、文件名、大小、时间。
- 图片点开进入无级缩放查看页，视频点开进入全屏播放页，帖子/评论文本点开阅读；长按文件可删除。
- 新增进程内下载任务表：图片、视频、帖子附件下载都会实时显示文件名、已下载/总大小、百分比进度条与完成/失败状态；「下载」分类每 0.9 秒自动刷新。
- 「清空下载记录」只清理完成/失败的记录，不删除已保存文件。

## 2.1.26 无级缩放与媒体手势

- 「我的 → 设置 → 显示与字体大小」改为两条独立滑杆：界面大小、字体大小均按 1% 步进连续调节，范围 60%–200%，应用后重启当前页生效。
- 小屏不再强制把用户手动设置的大界面压回小尺寸；自动适配仍保留为默认值，可一键恢复“自动界面 + 100% 字体”。
- 帖子/评论图片查看页新增 `ImageZoomActivity`：单指拖动平移，长按后上下拖动无级缩放，双击在适应屏幕/2.5 倍之间切换，底部滑杆按 1% 步进缩放；保存入口保留。
- 视频页改用 `TextureView`：底部「缩放/调速」滑杆支持 100%–400% 画面无级缩放、0.25×–3.00× 无级倍速；单指拖动平移、长按上下滑缩放、双击放大、点画面暂停。
- 倍速记忆上次选择；Android 6 以下仍可缩放，但系统不支持 `PlaybackParams`，倍速滑杆会禁用并提示。

## 2.1.25 评论显示与楼中楼修复

- 评论数改用服务端 `total_reply_num`，不再只显示当前页条数。
- 补全 `_(表情名)` 官方表情：按表情包接口映射成图片，未知表情显示名称标签。
- 补全评论图片：同时读取 `images`、HTML `<img>` 和 `struct_content` 里的图片/自定义表情。
- 楼中楼默认折叠，显示「展开楼中楼 N 条」；展开走官方 `getSubReplies`，补齐 `floor_id`，支持继续翻页。
- 楼中楼内显示「回复 @某人」、正文、图片、表情，并保留单独回复/删除入口。

## 2.1.24 修复游戏预约“用户未登录”

- 根因一：`preRegisterCheck` / `preRegister` 只认 `stoken` 形态的登录态，旧代码带完整社区 Cookie（含 `ltoken`、`cookie_token`、`account_id`），服务端会把账号识别成未登录，返回 `-100 用户未登录`。
- 根因二：`phone_type=0` 会被服务端判为“手机类型缺失”。账号已绑定手机时应传 `Bind=2`，用户手动输入手机号时传 `Self=3`。
- 修复后预约请求只带 `stoken + mid`，先用账号绑定手机试预约；需要手机号时再弹输入框，并用 `Self=3` 提交。
- 登录态缺少 `stoken` 时直接提示“当前登录缺少预约凭据，请重新登录米游社账号”，不再显示服务端笼统的“用户未登录”。

## 2.1.23 关于页检查更新

- 「我的 → 关于米游社手表版」新增「检查更新」按钮，通过 GitHub 公开 `update.json` 读取最新版本。
- 有新版本时显示版本号与「新功能」说明，点「下载安装包」走豆包下载直链，下载完成后自动调起系统安装器。
- 更新清单仓库：`honkainexusanima/MiyousheWatch-update`（只放版本号、豆包直链、SHA-256 和更新说明，不放源码）。
- 关于页版本号改为从 `PackageManager` 读取，不再硬编码。
- 保留 2.1.22 的 `gids` / HTML content / snake_case 发帖修复。

## 2.1.22 发帖链路修复

- 根因一：`releasePost/v2` 漏了必填 `gids`（社区 ID），服务端直接返回 `-1 param err`。
- 根因二：普通帖 `content` 必须是 HTML，不能传纯文本；之前 `plainFromHtml()` 把正文剥成纯文本，服务端返回无原因的 `-1`。
- 根因三：`WaterPostActivity` 用 snake_case 的 `forum_id` / `game_id`，而 `Api.publish()` 只读 camelCase，导致版块和社区 ID 都是 0；现已兼容两套字段。
- 修复后实测 `releasePost/v2` 返回 `retcode=0`，拿到 `post_id` 并可正常删除；标题限制与服务端对齐为 30 字。
- 发帖页删除「官方视频」「官方网页发帖」两个重复入口，只保留文字/图片；官方网页发帖降为底部备用链接。
- 不再静默选中第一个版块，改为上次使用版块；首次进入必须手动选择，避免发错版。

## 2.1.21 星布谷地签到

- 接入 `hyg_cn` 游戏签到与 `星布谷地` 社区签到，游戏签到从 6 项增至 7 项。
- 「Venus 工具」统一改名「签到工具」。旧签到方案首次打开自动勾选星布谷地。
- 社区经验 / 签到方案的 2 篇主帖改为第一篇完成后等待 15 秒再发第二篇，删除前等待 3 秒；降低连续发帖触发“操作频繁，请稍后重试”。

## 2.1.17 修复发帖 / 评论请求体

- 发帖：`releasePost/v2` 补上 `game_id`；当时误把普通帖 `content` 改成纯文本，2.1.22 已确认必须使用 HTML。
- 评论：`releaseReply` 的 `content` 改为纯文本，`structured_content` 改为 `[{"insert":...}]` 数组；`{"ops":...}` 会返回“内容错误”。
- 自动化评论同步使用数组 Delta。

## 2.1.16 极验改为 bind + verify，修复卡在“请完成验证”按钮

- 根因：`product:"popup"` + `appendTo` 只渲染一个 GT 按钮，实测该按钮没有任何 click/mousedown 监听，点不动。
- 修复：改用 `product:"bind"` + `area:"#captcha"`，不调用 `appendTo`，在 `onReady` 中直接 `captchaObj.verify()`，会渲染完整极验面板（九宫格/滑块）。
- 小屏适配：面板按可视区域等比缩放并居中（`--gt-scale`），240×320 下九宫格、关闭和确认按钮可完整显示。

## 2.1.15 签到极验进一步立即弹出

- 游戏签到遇到首个 `1034` / `success=1` 立即返回「需极验」，不再继续遍历同游戏的其他角色并等待 2–5 秒。
- 社区签到、社区经验、游戏签到中，已签 / 今日已完成的项目不再固定等待 1.2 秒；只有真正签到成功才短暂间隔，避免连续请求触发限流。
- 多个社区场景下，极验会在第一个需要验证的请求完成后立刻弹出，不再被后续项目拖住。

## 2.1.14 修复字体/数据迁移黑屏

- 「字体」和「应用数据迁移」两个页面构建完根布局后没有调用 `setContentView`，窗口只显示主题黑色背景。
- 两个页面补上 `setContentView(root)`，恢复内容显示。

## 2.1.13 全量应用数据迁移

- 新增「我的 → 设置 → 应用数据迁移」：把主账号、Venus 账号、Cookie、签到方案、多账号列表、主题、界面缩放、字体、自定义图标等全部 SharedPreferences 打包为一个 JSON 备份。
- 导出走系统文件保存器；新设备导入时覆盖本机账号与设置，自动重写字体/图标路径并重启生效。
- 备份不含图片缓存、已保存的帖子/视频；文件内含登录凭证，提示用户不要公开分享。

## 2.1.12 修复社区未登录 / 发帖评论失败

- 只登录过 Venus 工具账号时，主客户端 cookie 为空，社区首页和社区经验会显示未登录。
- 启动时把当前 Venus 账号镜像到主账号列表；Venus 新登录且主账号为空时同步一份。
- 社区经验发帖、评论恢复使用有效 Cookie，不再被判定为未登录。

## 2.1.11 社区签到极验立即弹出

- 社区签到只要首个请求返回 `1034`（或签到状态查询直接要求极验），立即中止本轮签到并弹出内置 GT3 窗口，不再等 9 个社区、游戏任务逐项跑完。
- 极验通过后带 `x-rpc-challenge / validate / seccode` 从头重跑；已完成的社区返回「已签 / 今日已完成」会跳过，不会重复签到。
- 处于等待极验的社区项显示「等待极验」，避免用户误以为卡住；验证窗口取消时保留「需极验」状态，可再点执行重试。

## 2.1.10 发帖请求体对齐官方网页端

- 发帖 `structured_content` 改为官方网页端同款数组字符串 `[{"insert":"正文\n"}]`；此前发的是 `{"ops":[...]}` 对象，服务端会返回「内容错误」。
- 非创作者不再提交 `is_profit=true`、`is_original`、`republish_authorization`；官方网页端对普通账号会直接删掉这些字段，带 `is_profit=true` 是 `param err` 的主要来源。
- 请求体补 `forum_cate_id=0`，去掉网页端不会提交的 `topics`、`game_id`；保留 `f_forum_id`、`topic_ids`、`view_type`、`lottery`、`block_reply_img`、`contribution_act`、`release_time_type`、`future_release_time`。
- 自动发帖、氵帖、手动发帖统一走上述字段；评论接口仍保留原来的 `{"ops":...}` 包装，避免破坏已验证可用的评论链路。
- 发帖遇 `1034` 时自动弹出内置 GT3 极验窗口，通过后带 `x-rpc-challenge / x-rpc-validate / x-rpc-seccode` 重试；手动发帖、氵帖队列、统一签到方案、社区经验页均已接入。
- 用修正后的请求体重放测试账号：不再返回 `param err` / 「内容错误」，但账号因连续调试被风控要求极验（`1034`），本次未能拿到新建帖 `post_id` 完成「发帖→删除」闭环；删除接口的实测结论仍见 2.1.9。

## 2.1.9 发帖/评论成功后立即删除

- 统一签到方案、社区经验页中的自动发帖和自动评论，在接口返回成功后立即调用删除接口：帖子删 `deletePost`，评论删 `deleteReply`。
- 删除成功后在日志标记「已删除」；删除失败保留内容并显示服务端错误码，不伪造删除成功。
- 发帖删除后清空 `lastPostId`，后续评论改为选择论坛内其他帖子，避免评论目标指向已删除帖子。
- 删除接口实测（测试账号 UID 418147975）：新建测试评论后 `deleteReply` 返回 `retcode=0`；删除旧测试帖后 `deletePost` 返回 `retcode=0`，再次读取该帖返回 `1102 post not exist`。
- 测试账号新建帖子仍返回「内容错误」，发帖接口本身未验证成功；本次只验证删除链路。发帖请求体已在 2.1.10 修正。

## 2.1.8 社区经验扩展到 9 个社区

- 签到方案中的「社区经验」由单社区扩展为 9 个社区，每个社区独立提供「打卡 / 发主帖 ×2 / 发评论 ×3 / 点赞 ×10」四项。
- 旧方案里的 `e_sign / e_post / e_comment / e_like` 会自动迁移到 9 个社区同名任务，不会丢失原有勾选。
- 执行时按社区顺序进行：先发主帖，再评论自己刚发的帖子，最后点赞该社区帖子；每个社区之间间隔 3 秒。
- 社区经验写操作仍优先使用主账号；Venus 签到和极验使用 Venus 账号。

## 2.1.7 签到闪退与字体导入修复

- `CheckInPlanActivity` 补进 AndroidManifest；此前首页「✓」或「我的 → 签到方案」启动该 Activity 会因未注册直接 `ActivityNotFoundException` 闪退。
- 字体导入后清空 `FontManager` 的已应用记录；新字体写回同一个 `custom.ttf` 时，现有文本控件不会再因为路径 key 相同而被跳过，导入后立即全局生效。
- 字体文件头识别补充 Apple TrueType `true` 与 PostScript `typ1`，减少有效字体被误判为无效。

## 2.1.6 社区经验发帖 / 评论修复

- 发帖、评论改走官方网页端当前在用的 `post/wapi/releasePost/v2`、`post/wapi/releaseReply`，并按 `forum_id / f_forum_id / view_type` 字段提交；旧 `post/api` 路径仅在 `-10001` 时回退一次。
- 评论优先评论自己刚发布的主帖，其次自己的帖子，最后才选版块普通帖，并跳过置顶、官方公告和非正常状态帖；失败会自动换下一帖，不再在同一条公告下连试三次。
- 发帖文案改成两套不同内容，降低重复内容被风控拒绝的概率。
- 统一签到方案执行社区经验时优先使用主账号，只有主账号未登录时才回退 Venus；签到与极验仍走 Venus 账号。
- 社区经验页固定使用主客户端账号，避免从 Venus 页面返回后误用 Venus 登录态。

## 2.1.5 统一签到方案

- 顶部搜索框右侧新增「✓」签到入口。
- 合并 Venus 社区 9 版块、Venus 游戏 6 项、社区经验自动项（打卡 / 发主帖 / 发评论 / 点赞）。
- 勾选项目后保存到本地，可随时修改；一键执行当前方案。
- 签到遇极验复用内置 GT3 窗口，验证后自动重跑。
- 「我的」页新增「签到方案」入口。

## 2.1.4 扫一扫网页登录码

- 扫一扫支持米游社网页登录二维码（`user.mihoyo.com/login-platform/mobile.html?...tk=...`）。
- 已登录账号扫描后调用 `app/scanQRLogin` 标记扫描，再经确认调用 `app/confirmQRLogin`，电脑网页直接登录。
- 按二维码里的 `token_types` 提交数组；网页码过期、取消、登录失效均有独立提示。

## 2.1.3 签到极验窗口

- `VenusTaskActivity` 遇到 1034 / success=1 自动弹出内置极验 GT3 窗口。
- `GeetestDialog` 使用 WebView + `gt.0.5.0.js`，API1 取 gt/challenge，API2 换 `x-rpc-challenge` / `x-rpc-validate` / `x-rpc-seccode`。
- 验证通过后自动重跑当前勾选任务；社区签到和游戏签到均注入极验头。
- 内置窗口不可用时保留官方验证网页兜底。

## 2.1.2 桌面小组件

- 新增 2×2 桌面小组件，可添加到桌面或锁屏（取决于桌面/锁屏是否支持 AppWidget）。
- 顶部显示当前应用图标、账号昵称（未登录显示“未登录”）；点击头像或标题进入首页，图标跟随「我的 → 设置 → 应用图标」的当前选择。
- 底部四个快捷入口：首页、论坛、发布、我的，点击直接跳到对应页签，不用先打开应用再找入口。
- 小组件不常驻后台、不主动联网，账号昵称读取本机登录状态；应用回到前台或账号切换后自动刷新。
- 说明：小组件依赖桌面启动器支持标准 Android AppWidget；部分手表桌面/锁屏可能不显示或不允许添加。
- 本版只编译，未做实机测试。

## 2.1.1 下载通知栏进度

- 保存图片、保存视频、保存帖子媒体、保存评论图片时，在通知栏显示“正在下载”进度条和百分比。
- 通知使用低优先级“下载进度”渠道，只响一次，不刷屏；下载完成或失败时更新为对应结果。
- Android 13+ 首次下载时申请通知权限；拒绝后下载仍继续，只是通知栏不显示进度。
- 下载逻辑仍是应用内 `HttpURLConnection`，不依赖系统 DownloadManager；短文件可能一闪而过。
- 本版只编译，未做实机测试。

## 2.1.0 社区互动增强

- 评论区显示他人 IP 属地（读取 `user.ip_region`），并在昵称右侧显示发评时间；自己的评论不显示 IP。
- 帖子详情菜单新增「转发到米游社」：优先直接调起米游社 App（`com.mihoyo.hyperion`）分享标题和帖子链接，未安装或无法直达时自动回退系统分享。
- 自己的评论右侧新增「删除」操作，二次确认后调用 `deleteReply`，成功后重新加载评论列表并同步评论数。
- 自己的帖子在帖子操作菜单中新增「删除本帖」，二次确认后调用 `deletePost`，成功后退出详情页。
- 保留并复用已有「☆ 收藏 / ★ 已藏」按钮，收藏与取消收藏路径不变。
- 用户主页的回复卡片也显示 IP 属地。
- 本版只编译，未做实机测试；删除接口在无登录态下只确认了路由存在，实际删除需登录后验证。

## 2.0.0 全局自定义字体

- 「我的 → 设置 → 字体」可导入 TTF / OTF 字体文件，复制到应用私有目录，不需要存储权限。
- 导入后立即应用到当前页面，返回其他页面时由 Activity 生命周期统一套用；异步加载的列表、动态创建的控件也会在布局后补套。
- 覆盖正文、标题、按钮、输入框、菜单等所有 `TextView` 系控件，保留原有粗体/斜体样式；WebView 网页内容不强制替换。
- 支持预览、显示当前字体名、一键恢复系统字体；字体文件会做 TTF/OTF 头部校验，非字体文件直接拒绝。
- 说明：部分系统 `AlertDialog` 由系统窗口绘制，字体可能仍为默认；应用内页面不受影响。
- 本版只编译，未做实机测试。

## 1.9.9 扫一扫登录其他设备

- 新增「我的 → 功能 → 扫一扫登录其他设备」：用本机摄像头扫描另一台设备上的米哈游游戏登录二维码。
- 识别原神 / 崩坏：星穹铁道 / 绝区零 / 崩坏3 / 未定事件簿 / 崩坏学园2 的游戏登录码，读取 `ticket`、`app_id`、`biz_key`。
- 先调用 `hk4e-sdk` 的 `qrcode/scan` 标记已扫描，再弹出确认框；确认后调用 `qrcode/confirm`，那台设备直接用当前账号进入游戏。
- 支持从相册导入二维码截图识别，也支持手动粘贴二维码链接或 ticket；相机权限被拒绝或手表无相机时仍可用这两种方式。
- 二维码解码使用内置 ZXing core（打包进 APK，不调用外部扫码应用）；未登录时提示先去登录。
- 说明：米游社网页登录码（`login-platform/mobile.html?tk=`）不属于游戏登录码，本版只确认游戏登录码。
- 本版只编译，未做实机测试。

## 1.9.8 自定义桌面图标与文字

- 「我的 → 设置 → 自定义桌面图标」可导入相册图片，自动裁成 256×256 方形，并填写最多 16 字的桌面文字。
- 通过桌面快捷方式实现自定义：Android 8+ 使用 `ShortcutManager.requestPinShortcut`，旧版使用 `INSTALL_SHORTCUT` 广播；快捷方式入口固定为 `.ShortcutActivity`，不受应用图标 alias 切换影响。
- 自定义图标同时用于未登录「我的」页头像；图片保存在应用私有目录，不申请存储权限。
- 说明：Android 不允许第三方应用在运行时直接修改已安装应用的名称，因此自定义文字落在桌面快捷方式上，而不是原始应用入口。
- 本版只编译，未做实机测试。

## 1.9.7 默认图标与未登录头像

- 新增默认图标 `ic_default`（用户上传的兔子图标），作为应用默认图标和未登录「我的」页头像。
- 图标切换保留 6 个选项：默认 / 原神 / 星铁 / 绝区零 / 崩坏因缘精灵 / 星布谷地；默认入口复用原 `.IconYs` 组件，升级时不会多出重复桌面图标。
- 启动时自动校准 activity-alias，只保留当前选择的图标入口。
- 未登录「我的」页的大“米”字替换为默认图标，尺寸 64dp。
- 本版只编译，未做实机测试。

## 1.9.6 修复「我的角色」

- 记录卡片接口改用正确鉴权：`getGameRecordCard` 需要 `x-rpc-client_type=2` + K2 DS1 + SToken；旧实现误用了战绩页的 client_type=5 + DS2，导致卡片只回 UID 或直接失败。
- 绝区零战绩路径由错误的 `/game_record/app/nap/api/index` 改为官方 `/event/game_record_zzz/api/zzz/index`；原神、星铁保持官方路径。
- 战绩请求头 Origin/Referer 对齐官方记录页，并按原神/星铁/绝区零设置对应 `x-rpc-page`。
- 移除不稳定的「活动」「成就」按钮；这两个没有稳定原生接口。未定、崩坏3 等没有稳定战绩接口的角色不再显示战绩按钮。
- 「官方记录」由应用内 WebView 改为「复制链接」，避免低 WebView 设备再次白屏；可复制到手机打开。
- 卡片接口失败时，回退到 `getUserGameRolesByCookie` 读取绑定角色，至少显示昵称、等级、服务器与 UID。
- 本版只编译，未做实机测试。

## 1.9.5 联网加载提速

- HTTP 连接改为复用：不再每个请求完成后 `disconnect()`，避免反复 DNS + TLS 握手；异常连接才丢弃。
- GET 网络抖动自动重试一次（120ms 退避），连接超时 9 秒、读取超时 18 秒，失败更快、重试更及时。
- 图片只下载一次：旧实现为取宽高会把同一张图请求两次，列表页图片流量和握手减半；仍保留内存 + 磁盘缓存与小屏降采样。
- 首页视频流 6 个社区并发拉取；关注流最多 12 个用户并发拉取，避免串行叠加等待。
- 首页增加上次内容缓存：切回页签或刷新时先显示旧内容，再后台更新；刷新失败不会清空页面。
- 兼容 gzip / deflate 响应。
- 本版只编译，未做实机测试。

## 1.9.4 原生登录器（默认不加载网页）

- 主客户端登录默认改为原生页：扫码 / 密码 / 短信 / Cookie 四入口，模仿 Venus 登录器；不再启动 `user.miyoushe.com` WebView。
- 扫码：本地绘制二维码 + 轮询，不依赖 WebView；密码 / 短信：原生请求，仅在服务端要求极验时弹出验证页；Cookie：直接导入。
- 旧官方网页登录保留在 Cookie 页的「官方网页登录（兜底）」，只有明确点它才加载 WebView。
- `LoginActivity` 收到的普通登录请求统一转原生页，原有各页面「去登录」入口无需改动；Venus 登录仍走同一组件但独立账号域。
- 本版只编译，未做实机测试。

## 1.9.3 Venus 账密登录极验

- 账号密码登录不再遇到 `-3101` 就停住：解析响应头 `x-rpc-aigis`，弹出极验 v4（WebView 加载官方 `gt4.js`，注入 `captchaId / riskType / session_id`）。
- 用户完成图标/滑块验证后，把 `session_id + Base64(validate)` 作为 `x-rpc-aigis` 重提同一登录请求，成功后才换 LToken / CookieToken 并写入 Venus 账号。
- 保留扫码与 Cookie 入口；极验关闭、加载失败或超时给出明确提示，不伪装登录成功。
- 新增 `assets/geetest_v4.html`，构建脚本已把 assets 打进 APK。
- 本版只编译，未做实机测试。

## 1.9.2 社区经验修复

- 「社区经验」自动发主帖改用官方 `releasePost/v2` 的 camelCase 字段：`postId / forumId / gameId / structuredContent / topicIdList / isOriginal / isProfit / viewType`，不再发送旧的 `post_id / forum_id / structured_content / view_type`。
- 「社区经验」页顶部按当前社区读取 `selfInfo.level_exps`，显示真实频道等级（如 `星布谷地 · 频道等级 · Lv4`）；未登录显示「未登录」，切换社区立即刷新。
- 签到完成状态补齐 gid 9（因缘精灵）与 gid 10（星布谷地）。
- 本版只编译，未做实机测试。

## 1.9.1 首页新增「星布谷地 / 因缘精灵」

- 首页游戏页签从 7 个扩到 9 个，新增 `星布谷地`（gid 10）与 `因缘精灵`（gid 9）。
- 页签顺序调整为：原神 → 星铁 → 绝区零 → 崩坏3 → 大别野 → 星布谷地 → 因缘精灵 → 未定 → 崩坏2，新增两个页签在首屏可见，未定 / 崩坏2 继续横向滑动查看。
- 推荐流使用 `webHome?gids=9/10`；无推荐时回退到官方版块 `947`（因缘精灵官方）/ `949`（星布谷地官方）。
- 视频流同时纳入 gid 9 / 10。
- 本版只做代码修改与编译，未做实机 / 模拟器测试。

## 1.9.0 发布修复 / 用户三栏 / 展示信息 / 我的四分类（可折叠）

- 发帖与评论：请求路径改为官方 `2.119.2` 的 `POST /post/api/releasePost/v2`、`POST /post/api/releaseReply`；发帖字段按 `PostReleaseBean` 使用 camelCase，`forumId` / `gameId` 固定为字符串；评论补齐 `content / structured_content / post_id / reply_id / game_uid / region / csm_source`。
- 用户主页：帖子 / 评论 / 合集 / 关注 / 粉丝 / 收藏六个 Tab 全部可用。“回复”改名“评论”，改用 `/instant_reply/api/comment/userReply`，并修复官方返回的 `post.reply` 嵌套解析；合集改用 `/collection/api/collection/userList`；收藏改用 `/painter/api/userFavouritePostList`。
- 展示信息：新增 `PrivacyActivity`，提供主页访问权限、帖子/动态、评论、收藏四项开关；读取 `GET /user/api/getUserCommunityInfo`，保存 `POST /user/api/userPrivacySetting`。服务端未登录或失败时明确区分“仅本机保存”与“已同步”。
- 「我的」页重排为四组：设置 → 功能 → 个人账户 → 关于。设置组含展示信息、主题、缩放、图标、本地保存、清缓存；功能组含氵帖、社区经验、游戏角色、Venus、我的帖子/评论/合集/关注/粉丝/收藏；个人账户组含账号切换、Cookie、编辑资料。
- 四组内容默认折叠，标题栏显示＋/−、分组名和条目数（6 / 10 / 3 / 1 项），点击标题栏展开或收起，展开状态写入本机 `Prefs`，下次进入保持。
- 账号实测：扫码登录 UID 418147975；评论、收藏、合集三栏均拉到真实数据；隐私读取成功。发帖 / 评论写接口在测试账号上仍返回 `-10001 invalid request`，已在界面给出明确提示，未伪造成功结果。

## 1.8.2 Venus 登录 / 多社区 / 搜索范围

- Venus 登录核心按 `MuxiaoWF/Venus` 最新提交 `9dd0827`（v0.0.12，2026-11-25）逐字段对齐：密码登录 `x-rpc-sdk_version / x-rpc-account_version=2.42.0`、空 `x-rpc-aigis`、passport salt + 完整 body 的 DS；短信、扫码、换票分别保持 Venus 的头部与 body 形态。
- 换票统一为 `POST /account/ma-cn-session/app/exchange`，字段顺序固定；扫码确认后先取 LToken（target 2）再取 CookieToken（target 4），Cookie 同时写 `ltoken_v2 / cookie_token_v2`，修复原扫码登录缺少 LToken 的问题。
- 删除旧 `LoginActivity` 的 `venus=true` WebView 登录分支；Venus 只走原生四入口 `VenusLoginActivity`，不再复用主客户端网页登录。
- 社区经验不再写死星布谷地：改为 9 个国服社区（崩坏3 / 原神 / 崩坏2 / 未定事件簿 / 大别野 / 星铁 / 绝区零 / 崩坏因缘精灵 / 星布谷地）3×3 选择器，按所选社区的主版块 `forum_id` 与 `gid` 执行签到、发帖、评论、点赞。
- 搜索新增「范围」选择：全站 / 某游戏全部分区 / 某游戏具体版块；帖子搜索把 `gids` 与 `forum_id` 传给 `painter/wapi/searchPosts`。小屏选择器改成 3 列 / 2 列紧凑网格，避免系统弹窗只露 3 行。
- 删除「我的角色」中必失败的「详情」按钮及对应 `showDetail()` 请求；保留角色卡片摘要、活动 / 战绩 / 成就和官方记录页兜底。

## 1.8.1 小屏与弹窗修复

- 240×320 导航面板标签高度从 40dp 提到 56dp；六个标签不再被压成细条，面板整体仍在屏幕内。
- 「游戏排序」改为自定义圆角深色 Dialog：单行标题、9 个游戏一次显示、自绘上下箭头和「取消 / 完成」；排序立即持久化到论坛 chip。
- 所有系统 AlertDialog 统一深色圆角皮肤，并把列表项压到 36dp；「界面缩放」4 个选项在 240×320 下全部可见，不再裁掉最后一项。
- Venus 登录页「重新扫码」记录进入前 UID；已登录状态直接返回时不再误关登录页。
- Venus 密码页实测：输入账号后按输入法「下一项 / Tab」可切到密码框，页面自动上滚，密码框和「登录 Venus」完整露出。

## 1.8 界面重构

- 移除 Android 4 风格底部六图标栏：顶部改为「常驻搜索框 + ☰ 小按钮」，六项导航折叠进按钮弹出的导航面板。
- 「首页 / 论坛 / 发现 / 消息 / 发布」去掉重复标题栏；当前页动作（刷新首页、游戏排序、全部已读、官方网页发帖）收进同一个面板。
- 「我的」不显示搜索框，顶部显示「我的」标题，☰ 仍可用于切换页面与账号管理。
- 主题在 Android 5.0+ 切到 Material NoActionBar，Android 4.4 用 DeviceDefault；加载动画由系统 ProgressBar 改为自绘圆点。
- 240×320 方屏：全局缩放上限 0.76、字号上限 0.90，顶部栏 46dp、导航面板 3×2 网格完整显示。

## 安装

```bash
adb install -r build/MiyousheWatch-armv7a.apk
```

手表未开 ADB 时，可在手表开发者选项中打开「ADB 调试 / 无线调试」，用 `adb connect <手表IP>:5555` 连接后安装。首次启动无需 Google 服务。

## 功能

### 首页

- 推荐流：调用网页端 `webHome`，按原神 / 星铁 / 绝区零 / 崩坏3 / 大别野 / 未定 / 崩坏2 切换。
- 关注流：读取本账号关注列表，聚合关注用户的最新帖子并按时间排序。
- 视频流：从推荐流与各版块中筛出带 `vod_list` 的视频帖，点击进入详情可打开全屏播放页（自动取 `resolutions` 中的 MP4 地址）。

### 论坛

- 游戏 → 版块两级切换，覆盖 `getAllGamesForums` 返回的全部国服游戏版块。
- 游戏 chip 直接显示该社区等级（如「原神 Lv16」）；版块上方再显示当前社区的「我的等级」，数据来自 `getUserFullInfo.user_info.level_exps[].game_id/level`。
- 三种排序：最新回复、最新发布、热门。
- 游戏顺序可自定义：右上角「游戏排序」或长按游戏名，用 ↑↓ 调整并持久化。
- 分页加载，滚动到底部点「加载更多」。

### Venus 工具（独立入口 + 独立登录）

- 「发现」顶部新增独立入口；「我的」只保留一个「Venus 工具」入口，避免重复。
- Venus 使用**独立账号体系**：Cookie、账号列表、当前账号全部存于 `venus_*` 键，与主客户端账号互不影响。
- 未登录时页面只显示一张「Venus 独立登录」卡和登录按钮；登录后显示当前账号卡，点卡片可切换、添加或退出 Venus 账号。
- Venus 登录改用原生四入口组件：扫码 / 账号密码 / 短信验证码 / Cookie，直接复用 Venus v0.0.12 的登录链路；不再借用主客户端 WebView 登录页。
- 页面精简为「账号卡 + 签到 / 抽卡记录 / 云游戏签到三条功能行」，去掉顶部重复账号按钮、切换文字和底部长说明。
- 「签到」按 Venus v0.0.12 对齐：社区 9 个版块 + 游戏 6 项，任意勾选后底部一键顺序执行并逐项显示成功 / 已签 / 需极验 / 失败。
- 签到页支持全选、清空、右上角「验证」；社区先读 `getUserMissionsState`，`can_get_points=0` 或 mission 58 已领奖直接判今日完成。

### 发现

- 搜索框已提到全局顶部：除「我的」外常驻搜索框，点击进入帖子 / 话题 / 用户搜索；「我的」页顶部只保留「我的」标题与折叠菜单按钮。
- 推荐话题：读取 `webHome.recommended_topics`，点击进入话题详情与话题帖子流。
- 社区工具：我的角色、我的收藏、我的合集、官方网页版；签到 / 抽卡 / 云游戏统一收进 Venus 工具。
- 全局深色 / 浅色主题，以及自动 / 紧凑 / 标准 / 大字体四档界面缩放；240×320 方屏强制收紧到 0.76 缩放并压缩字号。

### 搜索

- 帖子搜索：`painter/wapi/searchPosts`，按页加载；支持全站 / 游戏 / 具体版块范围，分别传 `gids` 与 `forum_id`。
- 话题搜索：`topic/wapi/searchTopic`，按游标加载。
- 用户搜索：`user/wapi/searchUser`（该接口不支持翻页，首屏 20 条）。
- 综合搜索并行聚合以上三类结果，可一键切到对应分类查看更多。

### 话题与合集

- 话题详情：封面、简介、浏览/讨论数、话题下帖子分页。
- 合集详情：封面、简介、帖子数/浏览数、合集内帖子分页；合集接口对游客有限制时提供网页打开兜底。
- 用户主页「合集」页签：本人账号读取 `collection/wapi/collection/list`，其他用户读取公开合集接口。

### 帖子详情

- 同时兼容 HTML 正文与图文帖的 JSON 正文。
- 多图展示、点击看大图并可保存到本地；视频帖使用「全屏播放视频」页播放，可一键保存视频。
- 评论区读取、加载更多、发表评论。
- 评论支持图片、系统 emoji、已保存的自定义表情图，可一键附加当前 UID；点「回复」可对他人评论追加楼中楼。
- 点赞 / 收藏 / 关注作者（登录态），均为可再次点击取消；点击作者进入用户主页。
- 点赞行下方新增「↻ 刷新帖子」与「↗ 转发 / 分享」：刷新会重新拉取正文、点赞收藏状态与第一页评论；转发调用系统分享，并带原帖链接兜底。
- 右上角「⋯」：保存本帖（文字 + 全部评论 + 图片/视频）、只保存文字与评论、转发/分享到其他应用、复制链接、查看本地保存。
- 单条评论右侧「存」可单独保存评论文字与配图。
- 保存目录为应用外置目录 `Android/data/com.miyoushe.watch/files/saved`，无外置存储时回退内部目录；不需要存储权限。

### 消息

- 四类通知：回复我的、主动 @ 我、收到的赞、系统通知。
- 每类 20 条一页，支持「加载更多」与未读数角标；点消息跳转原帖。
- 「全部已读」调用 `notification/wapi/clearUserGameUnread`。

### 发帖

- 版块选择（游戏 → 版块）。
- 标题 + 正文；正文支持选中文字后加粗、斜体、改颜色、改字号，内部转换为 Quill Delta（`structured_content`）与 HTML（`content`）。
- 图片：相册选图后走 `getUploadParams` 取 OSS 参数，直传图床；也支持粘贴图片直链，经 `upload/fetch` 转存。
- 图文帖按官方格式提交：`view_type=2`，`content` 为 `{"imgs":[...],"describe":"..."}`，封面取第一张图。
- 视频：原生发帖支持视频直链（写在正文）；本地视频请在发帖页右上角「官方网页」使用官方编辑器，网页容器已实现 `onShowFileChooser`，可直接选本地视频/图片上传。
- 发布走 `post/wapi/releasePost/v2`，成功后自动打开新帖。

### 我的

- 账号资料卡：头像、昵称、等级、认证、签名、关注 / 粉丝 / 帖子数。
- 多账号：本地保存多份 Cookie 与资料，右上角「账号」可切换、添加新账号、退出当前账号；切换后全局请求自动使用新账号。
- 我的帖子 / 我的回复 / 我的合集 / 关注列表 / 粉丝列表 / 我的收藏六个入口。
- 我的游戏角色：读取账号绑定的原神 / 星铁 / 绝区零 / 崩坏3 / 未定等角色卡片，显示等级、服务器、UID 与公开统计；每个角色提供详情、活动、战绩、成就入口。
- 战绩改为原生优先：直接请求 `game_record/.../index`，按活跃天数、成就数、宝箱/神瞳等字段展示；接口无数据或失败时，弹窗内给出官方记录页地址兜底，不再只打开空白网页。
- Cookie 导入 / 导出：主客户端与 Venus 独立账号分页管理，可复制完整 Cookie、只复制签到字段、导出 txt、剪贴板导入、文件导入；导入按字段合并并调用资料接口校验。
- 氵帖：预设多篇内容、选择版块、设置发帖间隔，按队列顺序发布并显示成功/失败日志。
- 社区经验：按星布谷地截图清单显示 7 类任务，一键执行可自动的打卡 / 发主帖 / 发评论 / 点赞。
- 用户主页同样有六个页签：帖子、回复、合集、关注、粉丝、收藏；支持关注/取关、分页。
- 编辑资料：打开官方账号中心 `user.miyoushe.com`，可改昵称、头像、签名（该操作由官方网页完成，客户端注入登录 Cookie）。
- Venus 工具（独立登录 + 批量签到 + 抽卡 + 云游戏）、清理图片缓存、退出当前账号。
- 深色 / 浅色模式、界面缩放、应用图标切换、账号切换 / 添加。
- 应用图标：内置默认图标（兔子）+ 5 个游戏图标（原神 / 星铁 / 绝区零 / 崩坏因缘精灵 / 星布谷地），在「我的 → 应用图标」切换，默认兔子图标；升级后启动会自动校准，避免桌面残留多个入口。

### 签到（Venus 克隆）

- 直接用 Venus v0.0.12 的 `BBSDaily / BBSGameDaily` 流程：社区 9 个版块（崩坏3、原神、崩坏学园2、未定事件簿、大别野、星穹铁道、绝区零、崩坏因缘精灵、星布谷地）+ 游戏 6 项（原神、星穹铁道、绝区零、崩坏3、崩坏学园2、未定事件簿）。
- 社区：先拉 `apihub/sapi/getUserMissionsState`，`can_get_points=0` 或 mission 58 已领奖视为今日完成；否则逐版块 `apihub/app/api/signIn`，SALT_6X + body 签名，版块间隔约 0.5–1.5 秒。
- 游戏：先 `getUserGameRolesByCookie` 取绑定角色，再 `event/luna/info` 查 `is_sign`，未签才提交 `event/luna/sign`；绝区零走 `act-nap-api`；角色间隔 2–5 秒。
- 状态码：`-5003` 已签，`1034` / `data.success=1` 需极验，`-100` 登录失效，`429` 冷却 10 秒后重试，最多 3 次。
- 缺 `cookie_token` 时用 `stoken + mid` 走通行证 V2 换票（`ma-cn-session/app/exchange`），并回写当前 Venus Cookie。
- 旧「签到中心」页面与代码已删除；人与人机验证统一从签到页右上角「验证」进入官方网页。
- **云游戏签到**：仍在 Venus 工具内单独入口，云原神 / 云绝区零「钱包查询即签到」，只需 `x-rpc-combo_token`。

### 抽卡记录

- 与 Venus `GachaLink` 对齐：登录 Venus 账号后，用 `getUserGameRolesByStoken + genAuthKey` 自动生成原神 / 绝区零链接；星铁仍用游戏内链接手动粘贴。
- authkey 按 Venus 规则做 `/ → %2F`、`+ → %2B`；原神 region `cn_gf01`，绝区零 `prod_gf_cn`。
- 分池统计抽数、五星（绝区零为 S 级）数量、出金率、当前垫抽与距保底；只读查询，不会修改账号。

### 视频

- 帖子视频不再内嵌小窗，改为「全屏播放视频」卡片。
- 播放页支持全屏、倍速（0.5× / 0.75× / 1× / 1.25× / 1.5× / 2×）、横竖屏切换、复制下载链接。
- 保存视频可选三种路径：应用外部视频目录、应用内部目录、系统下载 / MiyousheWatch（Android 10+ 走 MediaStore）。

### 扫码登录

- 登录页底部新增「扫码登录」：`createQRLogin` 取 `url + ticket`，用 Venus 源码同款 `io.nayuki.qrcodegen` 在本地渲染二维码（不加载 WebView / 官方网页），后台每 2 秒 `queryQRLoginStatus` 轮询。
- 支持 `Init / Created / Scanned / Confirmed` 状态提示；二维码过期（`-106` / `-3501`）会提示换码，最多换 4 次。
- `Confirmed` 后从 `tokens[0].token` 取 stoken、从 `user_info` 取 mid / aid，先用 `stoken + mid` 换 cookie_token，再保存账号资料。
- 二维码页由另一台手机扫描确认，也可复制二维码链接到其他设备打开；主客户端与 Venus 独立登录都可用。

### Cookie 管理

- 入口：我的 →「Cookie 导入 / 导出」；页面内切换「主客户端 / Venus」。
- 导出：完整 Cookie、只含 `cookie_token / ltoken / stuid / mid` 的签到字段、保存为 `saved/cookie_*.txt`。
- 导入：剪贴板或 txt 文件；按 cookie 字段合并，签到 Cookie 不会覆盖已有 stoken；保存前调用 `selfInfo` 校验，失败自动恢复旧 Cookie。

### 氵帖

- 入口：我的 →「氵帖」。
- 预设文本用单独一行 `---` 分成多篇；每篇第一行是标题，其余是正文。
- 选择版块（默认星布谷地 · 星空街市），设置 1–3600 秒间隔，点「开始按顺序发帖」；右上角「停止」立即中断。
- 逐篇调用 `post/wapi/releasePost/v2`，日志显示成功 / 失败 / post_id；登录失效会停止队列。

### 社区经验

- 入口：我的 →「社区经验」；按截图列出打卡 +5（1 次）、发主帖 +6（2 次）、发评论 +3（3 次）、点赞 +1（10 次）、被点赞 +2（10 次）、被回复 +4（10 次）、被收藏 +2（10 次）。
- 一键执行「打卡 / 发主帖 / 发评论 / 点赞」：打卡走 `bbsSign(10)`；发主帖 2 篇到星布谷地 · 星空街市；评论 3 条；点赞 10 个帖子，按 1.2–2 秒间隔限速。
- 「被点赞 / 被回复 / 被收藏」依赖其他用户，单账号无法自行制造；界面保留清单并标注「需他人互动」，不伪造、不刷量。


## 登录方式

主客户端保留网页登录：打开官方账号中心 `https://user.miyoushe.com/`，轮询 `CookieManager` 抓取 `ltoken` / `cookie_token`，保存后调账号资料接口校验。

Venus 工具使用独立原生登录（`venus_*` 存储），提供四种方式：
1. **扫码**：`createQRLogin` 取码，本地 QR 渲染，`queryQRLoginStatus` 轮询；
2. **账号密码**：`loginByPassword`，账号与密码走账号 SDK RSA 公钥加密；
3. **短信验证码**：`createLoginCaptcha` + `loginByMobileCaptcha`；
4. **Cookie**：粘贴 / txt 文件导入，支持完整 Cookie 与签到字段。

密码 / 短信登录成功后统一用 `ma-cn-session/app/exchange` 换 LToken 与 CookieToken，再写入 Venus 独立账号；若服务端要求极验（`-3101`），会提示改用扫码或 Cookie。

## 接口与签名

请求层位于 `Http.java`，统一使用米游社 App 通道头：

| 项目 | 值 |
| --- | --- |
| `x-rpc-client_type` | `2`（社区接口）/ `5`（游戏签到接口） |
| 社区 DS salt | `24cf11fb14a84f0683e7cadf7c788ba2`（K2） |
| 游戏 DS salt | `8fb73233f73e200aa1f818b5705d4442`（LK2） |
| 签到 DS salt | `t0qEgfub6cvueAPgR5m9aQWWVciEer7v`（SALT_6X，带 body） |
| 扫码登录 | `client_type=3`，DS 用 `xV8v4Qu54lUKrEYFZkJhB8cuOh9Asafs`（SALT_4X，带 body） |
| App 版本 | `2.119.2` |
| 设备 ID | 首次启动由 Android ID 派生 UUID，持久化 |

主要接口：

- 首页：`/apihub/wapi/webHome`、`/apihub/api/home/new`
- 版块：`/apihub/wapi/getAllGamesForums`
- 帖子：`/post/wapi/getForumPostList`、`/post/wapi/getPostFull`、`/post/wapi/getPostReplies`
- 用户：`/user/wapi/getUserFullInfo`、`/user/wapi/following`、`/user/wapi/followers`、`/post/wapi/userPost`、`/post/wapi/userReply`、`/post/wapi/userFavouritePost`
- 搜索 / 话题：`/painter/wapi/searchPosts`、`/topic/wapi/searchTopic`、`/user/wapi/searchUser`、`/topic/wapi/getTopicFullInfo`、`/post/wapi/getTopicPostList`
- 合集：`/collection/wapi/collection/{detail,userList,list}`、`/post/wapi/getPostFullInCollection`
- 消息：`/notification/wapi/getUserGameNotifications`、`/notification/wapi/getUserGameUnreadCount`、`/notification/wapi/clearUserGameUnread`
- 互动：`/apihub/api/upvotePost`、`/post/wapi/collectPost`、`/timeline/wapi/{follow,unfollow}`、`/post/wapi/releaseReply`
- 云游戏：`api-cloudgame.mihoyo.com/hk4e_cg_cn/wallet/wallet/get`、`cg-nap-api.mihoyo.com/nap_cn/cg/wallet/wallet/get`
- 发帖：`/post/wapi/releasePost/v2`、`/apihub/wapi/getUploadParams`、`/upload/fetch`
- 签到：`/apihub/sapi/getUserMissionsState`、`/apihub/app/api/signIn`、`/event/luna/{info,sign}`、`/event/luna/zzz/{info,sign}`
- 角色记录：`/game_record/card/api/getGameRecordCard`、`/game_record/app/{genshin,hkrpg,nap}/api/{index,act_calendar,achievement}`
- 换票：`passport-api.mihoyo.com/account/ma-cn-session/app/exchange`
- 扫码登录：`passport-api.mihoyo.com/account/ma-cn-passport/app/createQRLogin`、`.../queryQRLoginStatus`
- 抽卡：`public-operation-{hk4e,hkrpg,nap}.mihoyo.com`

接口路径与请求结构参考了：

- <https://github.com/UIGF-org/mihoyo-api-collect>
- <https://github.com/MuxiaoWF/Venus>
- 米游社网页端 JS 路由 chunk（发帖与图床上传结构由网页代码反查）
- UIGF-org/mihoyo-api-sdk、Womsxd/MihoyoBBSTools

## 工程结构

```
MiyousheWatch/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/miyoushe/watch/
│   │   ├── App.java / Prefs.java / Http.java / Api.java / Model.java
│   │   ├── Ui.java / Widgets.java / ImageLoader.java / RichText.java
│   │   ├── MainActivity.java / BaseTab.java
│   │   ├── HomeTab.java / ForumTab.java / DiscoverTab.java / MessageTab.java / ComposeTab.java / MeTab.java
│   │   ├── LoginActivity.java / VenusLogin.java / VenusLoginActivity.java
│   │   ├── QrLoginActivity.java / CookieActivity.java / WebActivity.java / PostDetailActivity.java
│   │   ├── SearchActivity.java / TopicActivity.java / CollectionActivity.java
│   │   ├── VenusActivity.java / VenusTaskActivity.java / VenusDaily.java / CloudSignActivity.java / GachaActivity.java / UserActivity.java
│   │   ├── WaterPostActivity.java / CommunityExpActivity.java / RoleActivity.java / VideoActivity.java
│   ├── java/io/nayuki/qrcodegen/（MIT，本地二维码，与 Venus 同源）
│   └── res/values{,-v21}/{strings,styles}.xml, res/drawable-nodpi/ic_{ys,sr,zzz,hna,planet}.png
├── build.sh
├── keystore.jks
└── build/MiyousheWatch-armv7a.apk
```

## 构建

依赖 JDK 17、Android SDK（platform 33 + build-tools 33.0.2）：

```bash
export SDK=/path/to/android-sdk
export JDK=/path/to/jdk-17
./build.sh
```

脚本依次执行 `aapt2 compile → aapt2 link → javac → d8 → zip → zipalign → apksigner`，产物固定为 `build/MiyousheWatch-armv7a.apk`。首次构建若没有 keystore 会自动生成。

## 已知边界

- 这是第三方客户端，非米哈游官方产品；使用登录态调用社区接口存在账号风险，请自行评估。
- 1.8.1 已在 Android 13 / 240×320 模拟器完成导航面板、排序弹窗、系统弹窗皮肤、Venus 二维码返回边界实测；Venus 密码 / 短信真实账号登录仍受极验与账号条件限制，未做账号级闭环。
- 扫码登录依赖 `createQRLogin` / `queryQRLoginStatus`；接口改版或风控时可能无法扫码，可退回 Cookie 导入。
- 原生密码 / 短信登录若被服务端要求极验（`-3101`），会提示改用扫码或 Cookie；极验本身需官方网页完成，不能保证每次验证后原生登录自动续跑。
- 社区经验中「被点赞 / 被回复 / 被收藏」需要他人互动，工具不代刷；「打卡 / 发主帖 / 发评论 / 点赞」的实际每日次数与是否计经验以服务端口径为准。
- 氵帖会真实发帖；间隔过短可能触发频率限制，建议 ≥ 30 秒并遵守版规。
- 角色详情 / 活动 / 战绩 / 成就的原生解析依赖官方记录接口结构，接口变更时战绩会退回官方记录页地址。
- 发帖、图床上传、消息列表、社区/游戏签到依赖真实登录 Cookie；若官方接口字段调整，可能需要在 `Api.java` / `ComposeTab.java` 中同步。
- 社区/游戏签到若返回 1034（极验），客户端内置官方验证页入口，但极验本身在 WebView 内完成；不能保证每次验证后原生签到自动续跑。
- 云游戏 Token 失效返回 -100，需要重新网页抓取或手动粘贴。
- 合集详情/用户合集接口对游客有登录限制；已提供网页打开兜底，登录后本人合集可原生浏览。
- 视频原生发布未实现本地文件直传，本地视频请走「官方网页」编辑器；播放已支持 MP4 分辨率列表。
- 仅实现国服（`.miyoushe.com` / `.mihoyo.com`），未接入国际服 HoYoLAB。
- 消息为前台拉取，不含系统级推送；手表端不申请通知权限。

## 2.1.19 游戏中心

- 发现页新增「游戏中心」，读取米哈游 14 款游戏（原神、星穹铁道、绝区零、崩坏3、未定、因缘精灵、星布谷地等）。
- 预约：`reception/api/preRegisterCheck` + `reception/api/preRegister`，支持单款预约和「一键预约全部」；要求手机号时弹窗补填。
- 下载：读取 `pkg.android_url`，用系统 DownloadManager 下载并调起安装器。
- 分享：复制安装包直链或游戏页链接，本地 ZXing 生成二维码，适配 240×320。

## 2.1.20 搜索历史

- 搜索成功后自动保存关键词、类型、分区和首屏结果快照到本地，最多 15 条。
- 搜索页空输入或点「历史」显示搜索历史；点历史条目可直接回看缓存结果，断网也可查看。
- 历史支持单条删除、清空全部、从历史结果一键刷新；缓存只保留首屏，避免占用过多存储。

## 2.1.21 星布谷地游戏签到与签到工具改名

- 星布谷地接入 Venus 游戏签到：`hyg_cn` + `e202611241658231`，使用 `/event/luna/hyg/info` 与 `/event/luna/hyg/sign`，并带 `X-Rpc-Signgame: hyg` 请求头。
- 游戏签到由 6 项增至 7 项：原神、星穹铁道、绝区零、崩坏3、崩坏学园2、未定事件簿、星布谷地。
- Venus 工具统一更名为「签到工具」：发现页卡片、我的页菜单、签到工具标题和登录提示一并更新。
- 搜索框旁「签到方案」新增星布谷地游戏项；旧方案首次打开自动勾选，之后跟随用户保存。
