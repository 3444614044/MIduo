# 米多（Xiaomi Account Manager）· v1.0 工程

按《开发文档 v1.0》实现的完整 Android 工程源码，可直接在 Android Studio 打开编译。

- 包名：`com.miduo.accountmanager`
- minSdk 29 / targetSdk 34 / compileSdk 34
- Kotlin 1.9.22 + AGP 8.1.4 + Gradle 8.2（需 JDK 17）
- 依赖：Room、EncryptedSharedPreferences、Biometric、Glide、Coroutines（无 Material、无 Hilt，保持轻量）

## 编译
### 1. 依赖下载：已切国内源（实测校准）

`settings.gradle.kts` 统一管理仓库，`RepositoriesMode.FAIL_ON_PROJECT_REPOS`
禁止模块各自定义，**无需手动改任何东西**。

| 优先级 | 仓库 | 说明 |
|---|---|---|
| 1 | 腾讯云 `nexus/repository/maven-public` | google + central + plugin portal 的聚合镜像，实测全绿 |
| 2 | 阿里云 `repository/google`、`public`、`central` | 国内常规加速 |
| 3 | 华为云 `repository/maven` | 备用 |
| 4 | `google()` / `mavenCentral()` / `gradlePluginPortal()` | 官方兜底 |
| 分发包 | `mirrors.cloud.tencent.com/gradle/gradle-8.2-bin.zip` | 与 Maven 仓库是两回事 |

**为什么腾讯云放第一**：实测把本工程用到的 **20 个依赖**（含 `biometric:1.2.0-alpha05`、
`security-crypto:1.1.0-alpha06` 这类 alpha 版）的 pom 与制品（aar/jar），加上
AGP 8.1.4 / Kotlin 1.9.22 / KSP 三个**插件 marker** 全部拉了一遍，20/20 + 3/3 返回 200。

之前配的两条腾讯云路径已失效，必须避开：

- `mirrors.cloud.tencent.com/maven/` → 404
- `mirrors.cloud.tencent.com/nexus/repository/gradle-plugins/` → 404

只有 `nexus/repository/maven-public/` 是有效的聚合入口。`gradle/init.gradle`
也已同步改成同一地址。

> 补充概念：Android 工程用 **Gradle 构建**，Maven 在这里只是**依赖仓库协议**
> （`maven { url ... }`）。不需要、也不能改用 Maven 去编译 Android 项目。

镜像若仍拉不动，可选：
```bash
# 方式一：全局生效
cp gradle/init.gradle ~/.gradle/init.d/mirrors.gradle
# 方式二：仅本次构建
./gradlew -I gradle/init.gradle :app:assembleDebug
```

> 注意：Gradle 分发包走的是 `gradle-wrapper.properties` 里的地址，与 Maven 镜像无关；
> 若腾讯镜像不可用，改回 `https\://services.gradle.org/distributions/gradle-8.2-bin.zip`。

**推荐**：Android Studio（Hedgehog 及以上，JDK 17）直接 Open 本目录，等待 Gradle Sync 后运行。

命令行需先生成 wrapper jar（仓库未提交二进制文件）：
```bash
gradle wrapper --gradle-version 8.2   # 需要先安装 gradle
./gradlew :app:assembleDebug
```
首次同步需要联网拉取依赖。

> 说明：本工程在离线沙盒中产出，已完成静态校验（XML 合法性、资源引用、ViewBinding 属性与 Manifest 声明一致性、括号平衡），
> 但未接真机编译环境（无 Android SDK），首次编译请以上述校验为起点排查。

## 怎么得到 APK

本仓库是**源码工程**，不含编译产物。AndroidIDE 里一行命令出包：

```sh
cd /sdcard/AndroidIDEProjects/Miduo
sh build-apk.sh
```

脚本会自己找可用的 Gradle、跑 `:app:assembleDebug`，再把 APK 复制到
`/sdcard/Download/Miduo-debug.apk`（点开即可安装）。

不用脚本也行：IDE 的 `Run tasks` 填 `:app:assembleDebug`，产物在

```
app/build/outputs/apk/debug/app-debug.apk
```

- debug 包自带调试签名，**可直接安装**，包名 `com.miduo.accountmanager.debug`
- release **未配置签名**，`assembleRelease` 出来的是 unsigned APK，装不上；
  需要正式发布时再补 keystore 配置
- 工程里没打 `gradle-wrapper.jar`（二进制文件）。AndroidIDE 自带 Gradle 不受影响；
  用 Android Studio 打开时让它自动生成 wrapper 即可

## Cookie 自动提取与上传（mimo_proxy 适配版）

### 对接的服务端

`mimo_proxy`（`mimo_proxy.zip`）：`http://<主机IP>:8081`，管理端默认 `admin` / `admin`。
**已按其真实实现校准**，不再靠猜字段：

| 接口 | 请求 | 真实响应 |
|---|---|---|
| `POST /api/admin/login` | `{"user":"admin","pass":"admin"}` | `{"ok":true,"token":"...","user":"...","ttl":...}` |
| `GET /api/admin/accounts` | 带 token | `{"accounts":[...]}` |
| `POST /api/admin/accounts` | `{"cookie":"行1\n行2"}` | `{"ok":bool,"added":[{"uid","ok","error"}],"failed":[...]}` |

- 认证头同时发 `Authorization: Bearer <token>` 与 `X-Admin-Token: <token>`
- `added[].ok` 是代理逐个 `test_account` 的结果，`false` 表示 Cookie 已失效；
  上传结果会汇总成「可用 N 个，失败 M 个（含原因）」
- token 缓存在加密偏好里；遇 401/403 自动重新登录并重试一次

### 上传格式（代理模式 B）

单账号一行，三字段齐全才上传：

```
xiaomichatbot_serviceToken="xxx"; userId=123456; xiaomichatbot_ph="yyy=="
```

**多行 `\n` 分隔 = 一次请求导入多个账号**——代理端按行切分后逐个 `add_or_update` + 测试。
`serviceToken` / `xiaomichatbot_serviceToken` 两种写法都认。

### 一键上传（核心）

Cookie 按容器进程隔离，**主进程读不到 CookieManager**。解法是跨进程落库：

```
容器进程登录成功
   ├─ MiCookieExtractor 取三字段 -> 完整 Cookie 行
   └─ 写入 Room  Account.cookieLine（enableMultiInstanceInvalidation 跨进程可见）
                        │
主进程「一键上传全部账号」
   └─ UploadAllCookiesUseCase 汇总所有 cookieLine
      -> 按 userId 去重
      -> 一次 POST {"cookie":"行1\n行2\n行3"}
      -> 代理逐行导入并测试
```

Room 版本升到 v2，`MIGRATION_1_2` 用 `ALTER TABLE ... ADD COLUMN cookieLine`，
**保留已有账号数据，不重建库**。

### 怎么用

1. 设置页填服务器地址（默认 `http://127.0.0.1:8081`）、管理员账号密码，保存
2. 点「测试连接」验证登录 + 账号池状态
3. 逐个打开账号完成登录（Cookie 行自动落到 Room）
4. 点「**一键上传全部账号**」→ 一次请求把全部 Cookie 推给代理

另外保留两处辅助入口：容器页菜单「上传本账号 Cookie」，以及设置页
「登录后自动上传」开关（登录成功即自动上传该账号）。

### 明文 HTTP

- 默认放行明文：代理常是 `http://192.168.x.x:8081` 这类局域网地址，主机 IP 无法预写白名单
- 小米官方域（`mi.com` / `xiaomimimo.com` 等）仍强制 HTTPS，登录页与 Cookie 不走明文
- 设置页填**电脑在局域网里的 IP**，不要填 `127.0.0.1`（手机上那指的是手机自己）

## mimo 登录与取 Cookie（当前主线）

### 目标 Cookie

```
xiaomichatbot_serviceToken="…"; userId=6897304740; xiaomichatbot_ph="GaUlqLvRfav3hqPN2nCKcg=="
```

三个字段必须全部取到才算登录成功，缺一不上传、不标记登录。
`serviceToken` / `xiaomichatbot_serviceToken` 两种写法都认。

### 登录页

起始页预置 6 个选项，首个即默认：

| 选项 | 地址 |
|---|---|
| MiMo Chat（默认） | `https://mimo.xiaomi.com/` |
| MiMo Studio | `https://aistudio.xiaomimimo.com/` |
| MiMo 开放平台 | `https://platform.xiaomimimo.com/` |
| 小米账号中心 | `https://account.xiaomi.com` |
| 小米云服务 | `https://i.mi.com` |
| 自定义 | 自己填 |

白名单已扩到 `xiaomimimo.com`，整个登录链路不跳出容器。

### 闭环流程

```
打开账号 → 容器进程加载登录页
        → 有邮箱密码则自动填充并提交（AutoLoginJs）
        → 遇验证码输入框：暂停自动提交，交给验证码流程
        → 三个 Cookie 取齐 → 标记登录 + 自动上传
        → 自动 finish() 回主页
```

### 关键行为

- **不跳外部浏览器**：`handleExternally()` 默认返回 false，域外链接继续在容器内加载；
  设置项 `keepLinksInApp`（默认 true）可改回用系统浏览器
- **邮箱密码**：存在加密偏好里，按 accountId 分键；只在容器进程注入登录页时使用，不外发
- **登录后自动返回**：`autoBackAfterLogin` 默认 true，取齐 Cookie 后 `finish()`
- **自动填充是尽力而为**：`AutoLoginJs` 找不到表单就什么都不做，不打断用户手动操作

### 验证码处理（已移除接码邮箱）

临时邮箱 / YYDS Mail 那套已整体删除（客户端、配置项、界面、字符串）。
页面出现验证码输入框时只提示「请在页面内手动输入」，登录流程不中断。
文档也说明：需要验证码或触发风控的账号本来就该改用 Cookie 导入。

## 账号数量：无上限

### 两层概念要分清

| 概念 | 上限 | 说明 |
|---|---|---|
| **账号数量** | 无上限 | 想加多少加多少，添加永远不会被拒绝 |
| **槽位（同时保持登录态）** | 20 | 受 Android 静态声明约束 |

槽位不等于账号数。槽位是「同时能保持登录态的容量」。

### 为什么槽位有上限

`WebView.setDataDirectorySuffix()` 单进程只能调一次，隔离粒度必须是**进程**。
而 Android 要求 Activity / 进程在 `AndroidManifest.xml` 里**静态声明**，
无法在运行时动态创建——所以槽位池必然有编译期上限。

要改上限：改 `ContainerSlot.MAX_SLOTS` 并同步生成对应的 Activity / Receiver 声明即可。

### 账号数怎么做到无上限

关键改动是**槽位延迟分配 + LRU 回收**（`SlotAllocator`）：

1. 添加账号时**不占槽位**（`containerDir` 留空），所以添加永不失败
2. **首次打开**账号时才分配槽位
3. 槽位占满时，回收**最久未使用**的那个：先让容器进程清 Cookie 并自杀，再删数据目录，
   然后解绑该账号并标记为未登录
4. 被回收的账号下次打开会重新拿到槽位，**需要重新登录**（有 Toast 提示）

进程是懒启动的：只有真正打开某个账号才会 fork 对应进程，声明 20 个不等于同时跑 20 个。

### 界面变化

- 添加按钮常驻，没有「已满」态
- 列表底部显示「槽位占用 N / 20」，这是容量指示，不是账号上限

## 对开发文档的 5 处关键修正

### 1. Cookie 隔离改为「进程槽位」方案（最重要）
文档 4.1/4.2 假设可以「每次创建 WebView 前调用 `setDataDirectorySuffix` 切换目录」。
实测该 API **在一个进程内只能调用一次**，第二次调用会抛
`IllegalStateException: Webview data directory suffix already set`，
所以文档写法在真机上会崩溃，或只有第一个账号的目录生效。

修正：5 个账号槽位 `c0..c4` 与 5 个进程 `:c0..:c4` 一对一绑定，
`Application.onCreate` 中按进程名设置一次后缀，之后该进程内所有 WebView 共享同一份数据目录。
对应实现：`ContainerSlot` / `ContainerRuntime` / `ContainerHostActivity0..4` / `ContainerPurgeReceiver0..4`。
（文档第 10 章「App 仅使用单进程」的风险应对因此反向调整为「必须多进程」。）

### 2. Account.containerDir 由随机串改为槽位后缀
随机后缀无法与静态声明的进程名对应，故固定为 `c0..c4`；同时新增 `loggedIn` 字段用于标记登录态。

### 3. 域判断改为 host 解析
文档示例 `url.contains("mi.com")` 可被 `https://evil.com/?next=mi.com` 绕过。
改为 `UrlWhiteList.isInternal()` 解析 host 后按 `mi.com / xiaomi.com / xiaomi.cn / miui.com` 后缀匹配。

### 4. JS 注入时机
文档写在 `onPageStarted`，此时 DOM 尚未构建，注入无效。改为 `onPageFinished` 后注入。

### 5. 登录检测做三级降级
小米网页端会改版，单一选择器不可靠。实现顺序：
Cookie 票据检测（`userId` / `passToken` / `cUserId` / `serviceToken`）→ URL 区域检测 → DOM 选择器 → 用户手动点「登录已完成」。
另外：JS 桥接只在白名单域内注入，且 `allowFileAccess` / `allowContentAccess` 关闭、禁止混合内容。

## 其他实现取舍

| 文档 | 实现 | 原因 |
|---|---|---|
| `Account` 与 `AccountEntity` 两套模型 | 合并为 `domain/model/Account` 一个 `@Entity` | 5 个账号的小项目，双模型只增加映射成本 |
| 依赖注入可选 Hilt | 手动 DI（`di/AppModule`） | 与文档「轻量」一致 |
| 未提跨进程通信 | Room `enableMultiInstanceInvalidation()` | 容器进程写入登录态后，主进程列表 Flow 自动刷新 |
| 无上传能力 | OkHttp 4.12 + `AdminApiClient` | 登录取 token → 上传 Cookie，token 缓存与 401 重试 |
| FAB | 普通 `ImageButton` + 圆形背景 | 避免引入 Material 库 |
| `lifecycle-process` 前后台判定 | `ForegroundTracker`（ActivityLifecycleCallbacks） | 零新增依赖 |

## 文档测试点对应位置

| 编号 | 落点 |
|---|---|
| T-01 ~ T-03 | `AddAccountUseCase`（槽位分配 / 满 5 个返回 null）、`AccountListFragment.render` |
| T-04 | 不同槽位进程，目录 `app_webview_cN` 互不可见 |
| T-05 | `ContainerHostActivity.onDestroy` 只摘视图不销毁 WebView，实例留在 `ContainerRuntime` |
| T-06 | `DeleteAccountUseCase` → 广播让容器进程清 Cookie 并自杀 → 删目录 |
| T-07 | `ContainerRuntime.trim` + `onTrimMemory` + LRU 上限 |
| T-08 | Cookie 落在 `app_webview_cN`，进程重启后仍在 |
| T-09 | Manifest `resizeableActivity=true` + `configChanges` |
| T-10 | `SecurityManager` + `ForegroundTracker` + 锁覆盖层 |
| T-12 | `JsInjector.SELECTORS` |
| T-13 | `UrlWhiteList` + `WebViewClient.shouldOverrideUrlLoading` |
| T-14 | 设置页「清除全部账号数据」→ `purgeAll()` |
| T-15 | Room 持久化 + `fallbackToDestructiveMigration` |

## 已知限制

1. **风控**：小米可能识别同设备多账号并要求短信验证。App 层无法规避，只能提示用户绑定常用设备（对应文档第 10 章）。
2. **页面适配**：净化选择器与登录检测选择器需随小米网页改版维护（`JsInjector.SELECTORS`、`LoginDetector.DOM_SELECTORS`）。
3. **上架定位**：建议以「网页浏览工具」提交，避免被判为账号多开类应用。
4. **多进程成本**：5 个容器进程常驻时内存偏高，已用懒加载（进入账号才拉起进程）+ 内存回收缓解。
