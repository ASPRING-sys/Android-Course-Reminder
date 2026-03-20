📅 我上早八 - 大学生课表助手 (UniSchedule) 一款专为大学生打造的、支持 Word 课表自动解析与锁屏实时提醒的 Android 应用。

✨ 功能亮点 智能解析：支持直接导入学校导出的 .docx 格式课表，自动处理单双周、变态周次（如 1-12, 1,3,5 周）。

实时倒计时：首页动态显示距离下一节课的分钟数，临近上课自动变红高亮。

锁屏/通知栏同步：基于 AlarmManager 的系统级唤醒机制，在下课瞬间自动更新下一节课信息。

桌面小组件：无需打开 App，在桌面即可一眼看到今日行程。

视觉反馈：根据课程状态（未开始、上课中、已结束）自动切换卡片背景色。

🛠️ 技术栈 语言：Kotlin

存储：Room Database (SQLite)

异步：Coroutines & LifecycleScope

解析：Apache POI (用于处理 Word 文档)

架构：MVVM 简化版 + Repository 模式
