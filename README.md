# BMusicDownloader

把已经下载到本机的 B 站缓存解析成可随时收听的音频：**MP3 320 kbps** 或 **M4A（AAC 256 kbps）**，并把缓存自带的封面和歌词写入音频文件本身。

Android 原生应用，Kotlin + Jetpack Compose + Material 3；页面采用有机曲线、圆角卡片与波浪进度条。不会修改 B 站客户端，没有网络权限，全部在本机处理。

## 界面

| 首页 | 曲目与导出设置 | 曲目编辑 |
| --- | --- | --- |
| ![首页](docs/screenshots/home.png) | ![曲目与导出设置](docs/screenshots/tracks.png) | ![曲目编辑](docs/screenshots/editor.png) |

![导出完成](docs/screenshots/exported.png)

![封面裁剪](docs/screenshots/crop.png)

## 功能

- **两种来源**：通过系统文件选择器选择一个缓存目录，或一个 `.zip` 压缩包；压缩包内可以有多首缓存。
- **批量解析**：识别新版 B 站缓存的 `entry.json`、`audio.m4s`、缓存封面与 `subtitles/*.subtitle`。视频分片与弹幕不会复制或解析。
- **批量导出**：逐首转码，显示单曲进度与整批进度；可以中途取消，已完成并保存的文件会保留。
- **单曲改名**：点按任意曲目，单独修改导出文件名；文件名不再被强制当作音频标签。
- **高级标签**：曲目编辑的「高级选项」可单独设置歌曲标题、艺术家、专辑；默认标题跟随导出文件名，艺术家取缓存 UP 主，专辑为 `BMusicDownloader`。清空艺术家或专辑则不写入对应标签，并可一键恢复默认。
- **封面与裁剪**：可选择缓存自带的视频封面、一张自定义图片（JPG/PNG/WebP，自动缩为最长边不超过 1600 像素的 JPEG），或不用封面；选中封面后可进入全屏裁剪，拖动平移、双指缩放，支持原始 / 1:1 / 4:3 / 16:9 比例，缓存原图不会被修改。
- **歌词烧录**：每首可选用缓存字幕、导入自定义 `.lrc` 文件，或关闭；MP3 写入 ID3v2.4 **SYLT** 逐句同步歌词并保留带时间戳的 LRC 文本歌词，M4A 写入带时间戳的 LRC `©lyr` 标签。
- **格式与目录**：MP3 或 M4A 可选；保存目录、格式等设置清楚可见；重名时自动改成 `name (2).mp3`，不会覆盖已有文件。
- **清晰反馈**：每首显示待导出、转码进度、已保存的实际文件名或失败原因；FFmpeg 日志尾部可在失败详情中查看。
- **离线与隐私**：没有 `INTERNET` 权限，没有账号、统计或广告 SDK；缓存原文件不会被修改。

## 歌词烧录：LRC 文本与 SYLT 逐句同步

MP3 / M4A 是音频容器，没有可以显示视频子画面的画面轨。本项目的“歌词烧录”把歌词**写进音频文件的歌词标签**，不生成视频，也不另存一个 `.lrc` 旁车文件：

- **两种来源**：缓存里的 Bilibili 字幕 JSON（`body[].from / to / content`），或用户在曲目编辑中导入的 `.lrc` 文件。LRC 解析支持 `[mm:ss.xx]`、`[mm:ss.xxx]`、一行多个时间戳和 `[offset:...]`，文字编码支持 UTF-8、UTF-16 BOM 与 GB18030。
- **LRC 文本标签**：生成带时间戳的 LRC，例如 `[00:12.70]♪ 月光芒永不迷途 ♪`，写入 MP3 的 `lyrics`（USLT）标签与 M4A 的 `©lyr` 标签。
- **MP3 逐句同步**：另外写入 ID3v2.4 的 `SYLT` 帧（UTF-8、毫秒时间戳、内容类型 lyrics）。支持 SYLT 的本地播放器可随播放时间显示/高亮每一句歌词。原有封面（APIC）与 USLT 文本标签都会保留。
- **范围**：不解析逐字歌词（如 KRC 等）或在线歌词，也不会把歌词合成到视频画面里；M4A 没有同样通用的 SYLT 帧，只写带时间戳的 LRC 文本，逐句显示取决于播放器是否解析 `©lyr` 内的 LRC。

封面会作为音频附带的图片写入容器：MP3 为 ID3v2.4 APIC（`attached_pic`），M4A 为封面图流。默认同时保留标题、UP 主、专辑（`BMusicDownloader`）和来源视频编号。

## 使用方法

1. 在 B 站客户端正常缓存需要的视频（本应用不登录、不下载、不接触客户端）。
2. 把缓存所在目录或其 ZIP 放到系统文件选择器可访问的位置，例如「下载」或「音乐」。Android 11 及以上会限制访问 `Android/data`；若不能直接选择，请先把自己的缓存目录复制或压缩到可访问位置，再在应用里选择。
3. 点「选择文件夹」或「选择 ZIP」。应用只把解析需要的小文件复制到私有暂存区，并显示识别出的曲目。
4. 点按曲目可修改文件名，在「高级选项」中修改歌曲标题、艺术家、专辑，裁剪或更换封面，选择歌词烧录来源（缓存字幕 / 自定义 LRC / 不烧录），以及是否导出这一首；勾选框可临时排除某首。
5. 在「导出设置」中选择 MP3 / M4A、保存目录、是否内嵌封面与「歌词烧录」，然后点底部「开始导出」。
6. 首次选择保存目录时，按系统提示允许访问该目录；应用会记住该目录的持久授权。

### 输入与输出规则

- **新版缓存**：目录或 ZIP 中任意层级包含 `entry.json` 的缓存条目，需要至少有可读取的 `audio.m4s`（或 `audio.blv` / `audio.flv` / `audio.aac` 等音频文件）。优先读取 `<type_tag>/audio.m4s`。
- **保底识别**：如果整个选择中没有发现任何 `entry.json`，包含 `audio.*` 的文件夹会作为普通音频导出，标题取文件夹名，UP 主未知；没有缓存元数据时不会猜测 UP 主或字幕。
- **多份字幕**：同一首缓存有多份 `.subtitle` 时，选择顺序为：人工字幕优先于 AI 字幕、中文优先于其他语言、再按文件名。当前界面每首只使用这一份默认字幕。
- **自定义 LRC**：在曲目编辑中点「选择 LRC 歌词文件」。文件上限 1.5 MB，必须至少有一行带时间戳的歌词；解析成功后它会成为该曲的歌词来源（也仍可切回缓存字幕）。解析失败只给出提示，不会改掉原来的选择。系统文件选择器不按 MIME 过滤 `.lrc`，因为不同 ROM 对它的 MIME 标注不一致。
- **高级标签**：高级选项中的「歌曲标题」写入 `title`，「艺术家」写入 `artist`，「专辑」写入 `album`；MP3 与 M4A 使用同一组覆盖值。标题留空或恢复默认时跟随导出文件名；艺术家默认取缓存 UP 主，专辑默认 `BMusicDownloader`。清空艺术家/专辑会明确不写对应标签。带时间戳的 LRC 歌词头部（`ti` / `ar`）也使用覆盖后的标题与艺术家。
- **封面裁剪**：在封面区点「裁剪缓存封面」或「裁剪自定义封面」进入全屏裁剪；视口就是输出区域。1:1 / 4:3 / 16:9 会按对应比例覆盖填满视口，默认「原始」保持原比例；可拖动平移与双指缩放。裁剪结果另存为私有 JPEG（最长边 ≤1600），不会改动缓存原图；缓存封面可点「恢复原封面」撤销裁剪。
- **MP3 标签顺序**：FFmpeg 以 ID3v2.4 写出标题、UP 主、专辑、封面、USLT 歌词等；随后在发布到保存目录前，应用在自己的临时 MP3 上追加 SYLT 帧。SYLT 写入失败会让该曲导出失败，不会把不带同步歌词的半成品当作成功结果发布。
- **压缩包**：支持 `.zip`（UTF-8 或由 Windows 生成的 `\` 分隔路径），不处理嵌套压缩包、RAR 或 7z。压缩包上限 2 GB，解压后复制内容上限 4 GB，并有文件数与目录深度限制以防异常压缩包。
- **格式**：MP3 使用 `libmp3lame` 320 kbps；M4A 使用 FFmpeg 内置 AAC 编码器，目标 256 kbps，启用 `+faststart`。两者都是有损重编码，不是无损复制。
- **封面**：优先使用当前选中的封面来源；缓存来源会使用手动裁剪后的副本（如有），否则使用缓存文件夹里的 `cover.jpg`、`cover.jpeg` 或 `cover.png`。没有可用封面时只导出音频；关闭导出设置里的「内嵌封面」也不会写封面。
- **最终文件**：先写入应用 cache 里的临时文件，转码完成后再复制到用户选的目录。目标目录已有同名（不区分大小写）时自动追加序号；如果复制失败会删除不完整的目标文件。
- **暂存**：导入的副本和自定义封面位于应用私有目录；下次冷启动会清理未使用的暂存内容。系统「清除数据」会一并移除它们。

### 验证过的范围

- 已在 `PRIVATE_TEST_DATA` 中的两份 B 站真实缓存（各约 3.5 MB 音频，带 2560×1440 封面，其中一份有 35 句 AI 字幕）上完成电脑 FFmpeg 集成测试：MP3 的 SYLT 35 句可逐条读回，APIC 封面、USLT 歌词与其他标签保持不变。仓库不会提交这个目录。
- 已在 **Redmi Note 11 5G（Android 13、arm64-v8a）** 上通过自动点击安装脚本与 ADB 验证：ZIP 导入两首，为第一首导入 3 句的 `custom_lyrics.lrc`，保存后导出 MP3；独立解析导出文件的 ID3v2.4，SYLT 条目为 `(1000ms, 自定义歌词第一句)`、`(5500ms, 自定义歌词第二句)`、`(9250ms, 自定义歌词第三句)`，USLT LRC 与 320 kbps 音频、封面、标题标签也都正确。
- 又在同一设备上验证高级标签与封面裁剪：将歌曲标题改为「星炬不熄 · 自定义标题」、艺术家改为「自定义艺术家」，把 2560×1440 缓存封面按 1:1 裁剪并平移后导出 MP3；`ffprobe` 显示 `title` / `artist` 为自定义值、`album` 保持默认、LRC 头部同步更新、封面变为 **1440×1440**，并保留 35 句 SYLT 与 320 kbps 音频。
- 同一设备上通过原生 FFmpegKit 插桩测试验证 MP3 的 SYLT 往返、M4A 的歌词标签、两种编码器与封面图流。
- 已在本机实际跑通 ABI 分离打包：`arm64-v8a` 包只含 `arm64-v8a` 原生库，`x86_64` 包只含 `x86_64` 原生库；APK 使用同一公开签名，文件名以构建时的版本号结尾。
- 其他机型、Android 8–12 与旧版 `.blv` 缓存尚未逐项实机验证；`.blv/.flv` 回退属于兼容性尝试。

## 构建

要求：JDK 17 或更新（CI 用 JDK 21）、Android SDK Platform 35、Android Build-Tools 35；可访问 Google Maven / Maven Central 下载依赖。Gradle wrapper 会使用 Gradle 8.9。

当前版本在 `gradle.properties` 的 `APP_VERSION_NAME` / `APP_VERSION_CODE` 中维护，由维护者手动修改；构建脚本、CI 与测试只读取这两个值，不会改写版本号。

### 本地 ABI 分离打包

```powershell
# 默认：分别构建 arm64-v8a 与 x86_64 两个签名 release APK
.\build_release_apk.bat
# 只构建一个 ABI
.\build_release_apk.bat arm64-v8a
.\build_release_apk.bat x86_64
# 等价的专用批处理入口
.\build_release_arm64.bat
.\build_release_x86_64.bat
```

输出文件位于 `dist\`，APK 文件名末尾带版本号：

- `dist\BMusicDownloader-arm64-v8a-release-<版本>.apk`
- `dist\BMusicDownloader-x86_64-release-<版本>.apk`

`build_release_apk.bat` 会对每个选中的 ABI 运行 `:app:assembleRelease -Pabi=<abi>`，复制到独立文件并打印每个 APK 的 SHA-256；无参数等于 `all`，不会生成同时包含两个 ABI 的合并包。需要配置 `ANDROID_HOME` 或 `local.properties`；仓库不会提交本机的 SDK 路径。

也可以直接使用 Gradle（产物仍在 `app/build/outputs/apk/release/app-release.apk`）：

```powershell
.\gradlew.bat :app:assembleRelease -Pabi=arm64-v8a  # 只含 arm64-v8a
.\gradlew.bat :app:assembleRelease -Pabi=x86_64    # 只含 x86_64
.\gradlew.bat :app:assembleRelease                 # 仅开发调试用：两个 ABI 合并
.\gradlew.bat :app:assembleDebug
```

Linux / macOS：`chmod +x gradlew` 后用 `./gradlew :app:assembleRelease -Pabi=<abi>`。

### 测试

```powershell
# JVM 单元测试 + 用电脑 ffmpeg 的真实转码集成测试
.\gradlew.bat :app:testDebugUnitTest
# 可选：让真实私有缓存测试运行（仅本机读取，不会打包）
$env:BMURSIC_FIXTURE_ROOT = (Resolve-Path .\PRIVATE_TEST_DATA).Path
.\gradlew.bat :app:testDebugUnitTest
# Android lint
.\gradlew.bat :app:lintDebug
```

当前 12 个测试类共 35 项 JVM 测试；在没有设置 `BMURSIC_FIXTURE_ROOT` 的环境里，私有夹具测试会被跳过；系统没有 `ffmpeg`/`ffprobe` 时真实转码测试也会被跳过。

设备端原生插桩测试（本机 MIUI 的 Gradle 自动安装可能报 `INSTALL_FAILED_USER_RESTRICTED`，可以改为手动安装后运行）：

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r -e class com.bmursic.bmusicdownloader.data.FfmpegInstrumentedTest com.bmursic.bmusicdownloader.debug.test/androidx.test.runner.AndroidJUnitRunner
```

### 自动点击真机安装确认

在 MIUI / HyperOS 等手机上，`adb install` 会弹出“继续安装”等确认框。`tools/adb_install_auto.py` 会一边执行安装，一边通过 `uiautomator` 查找系统安装器窗口并自动点击“继续安装 / 安装 / 允许”等确认，不需要在手机上手动点；它不会点击“取消”，也不会修改系统设置。

```powershell
python tools/adb_install_auto.py dist/BMusicDownloader-arm64-v8a-release-VERSION.apk --serial YOUR_SERIAL
python tools/adb_install_auto.py app/build/outputs/apk/debug/app-debug.apk --serial YOUR_SERIAL
python tools/adb_install_auto.py app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk --serial YOUR_SERIAL --test
```

脚本依赖 Python 3（仅标准库）与 adb；设备序列号来自 `adb devices`。本轮真机验收通过该脚本安装最终 release 与插桩 APK，然后在同一台 Redmi Note 11 5G 上完成导入、改名、保存目录、两次导出和 `ffprobe` 核对。

## GitHub Actions：手动选择 ABI → 草稿 Release

`.github/workflows/android.yml` **只在手动触发时运行**，不会在每次 commit / push 或 pull request 时自动启动。

在 GitHub 的 **Actions → Android CI → Run workflow** 中：
1. 从 `abi` 下拉框选择 `arm64-v8a`、`x86_64` 或 `both`（`both` 会分别构建两个 APK，并上传到同一个草稿）。
2. `release_tag` 可选；留空时单 ABI 用 `v<版本>-<abi>`，`both` 用 `v<版本>`。重复运行相同 tag 会更新已有**草稿**里的同名附件；若该 tag 已经是已发布 Release，则拒绝修改。
3. 先由 `verify` 任务运行测试和 lint；再对选中的每个 ABI 运行 `:app:assembleRelease -Pabi=<abi>`，生成 `BMusicDownloader-<abi>-release-<版本>.apk` 和对应的 `.sha256`。
4. 用 `apksigner` 校验签名后，通过 GitHub API 创建或更新 **draft Release** 并上传 APK / 校验值。工作流不会执行发布操作。
5. 运行摘要会给出草稿链接；请到仓库的 **Releases → Drafts** 检查附件、写发布说明，确认无误后手动点击 **Publish release**。

工作流只在手动触发时运行，并在工作流顶层声明 `permissions: contents: write` 供创建草稿 Release 使用（仓库默认的 Workflow permissions 为只读，只在 job 层声明会被限制）；不需要额外的密钥库 Secret，因为 release 使用的是公开的个人签名。草稿 Release 在手动发布前不会出现在公开 Releases 列表中。

## 公开签名与下载来源

仓库有意公开了 `signing/bmursic-public.keystore`（alias `bmursic`，store/key 口令均为 `bmursic-public`），让任何人在自己电脑上重新执行 `build_release_apk.bat` 后，生成的同包名 APK 可以与已有安装包覆盖安装。

> **请先确认 APK 的下载来源，再决定是否安装。** 这把签名是公开的，任何人都能拿到相同证书并给任意 APK 签名；签名一致并不等于来源可信、内容未被修改或官方发布。README 不提供官方下载地址，也不把签名校验当作真实性验证。请只从你信任的代码托管页面、Actions 运行记录或自己在本机构建的结果获取安装包。

公开证书的 SHA-256（仅用于辨认是否为同一把公开证书，不是信任依据）：

```
15:64:88:9E:A1:74:6F:B8:97:72:8C:D5:20:49:79:4A:AC:36:98:9B:BD:81:06:8A:85:AF:75:D3:16:D4:13:BD
```

## 项目结构

```
app/src/main/java/com/bmursic/bmusicdownloader/
  core/scan/       B站缓存、字幕与文件筛选的纯 Kotlin 解析
  core/text/       LRC 解析/格式化与文件名规则
  core/lyrics/     ID3v2.4 SYLT 逐句歌词的写入与读回校验
  core/image/      封面裁剪视口的坐标映射与边界校验
  core/ffmpeg/     输出参数构建（封面、LRC、标签、编码器）
  data/            SAF 目录/ZIP 导入、封面暂存、目标目录发布、FFmpegKit 封装
  ui/              Compose Material 3 首页、曲目编辑、主题与波浪曲线组件
  MainActivity.kt / BMusicDownloaderApplication.kt
app/src/test/      JVM 单元测试、电脑 FFmpeg 集成测试、真实缓存测试
app/src/androidTest/ 原生 FFmpegKit 插桩测试
signing/           公开签名（有意提交）
.github/workflows/ GitHub Actions CI
build_release_apk.bat  Windows ABI 分离签名打包（默认两个 ABI）
build_release_arm64.bat / build_release_x86_64.bat  单 ABI 批处理入口
gradle.properties    版本号与构建属性
tools/adb_install_auto.py 真机安装时自动点击系统安装确认
THIRD_PARTY_NOTICES.md / LICENSE
docs/screenshots/  界面截图
```

## 许可与第三方组件

应用代码按根目录 [LICENSE](LICENSE) 的 **GPL-3.0** 发布。音频转码使用 Maven Central 的 `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.9`（FFmpegKit 的社区维护分支，LGPL-3.0 音频构建）；该 AAR 随包附带 FFmpeg 及各音频组件的许可原文。详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

电脑上的 `ffmpeg` / `ffprobe` 只由测试或人工验证时调用，不复制进仓库或 APK。

## 已知限制

- 应用只面向 Android 8.0 及以上（minSdk 26）；每个 ABI 包只含对应原生库，可用 ABI 为 `arm64-v8a` 与 `x86_64`，不包含 32 位 FFmpeg。
- MP3 的逐句歌词是 SYLT 标签，实际显示与高亮取决于播放器支持；M4A 仅有带时间戳的 LRC `©lyr` 文本；“多语言缓存字幕选择”当前未实现，按默认顺序取一份。
- 不能绕过 Android 的分区存储直接选择 `Android/data`；请把缓存目录或 ZIP 放到可访问位置。
- 仅支持 ZIP 与 B 站当前 `entry.json + audio.m4s` 缓存结构；旧式缓存只做音频文件回退，旧式分片含义与更多变体需要额外验证。
- 暂存草稿只保存在当前应用进程内；进程被系统杀死后会清空列表（已导出的文件不受影响）。保存目录授权会持久化。

## 隐私

应用没有声明 `INTERNET` 权限，没有登录、遥测、广告或远程配置。选择来源后，只把缓存内的元数据、音频、封面、字幕以及用户主动选择的 `.lrc` 文件读取到本地；导出的音频只会写入用户明确选择的目标目录。
