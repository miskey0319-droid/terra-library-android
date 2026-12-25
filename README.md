> 📮 **Telegram: [@miskey0319](https://t.me/miskey0319)** · GitHub: [@miskey0319-droid](https://github.com/miskey0319-droid)

# 泰拉文库 · Android 离线版

把 [terra-library.pages.dev](https://terra-library.pages.dev)（明日方舟五语剧情阅读器）
封装成独立 Android 应用：WebView 壳 + 全部剧情文本离线包。

**下载：[terra-library-v1.2.4-offline.apk](https://github.com/miskey0319-droid/terra-library-android/releases/download/v1.2.4/terra-library-v1.2.4-offline.apk)**（约 338 MB）

> 附件实际叫 `terra-library-v1.2.4-offline.apk`——GitHub 会剥掉文件名里的中文，
> 内容和本地那份「泰拉文库-v1.2.4-离线版.apk」完全一样。

---

## 特性

- **剧情文本 100% 离线**：5918 个剧情数据 JSON + 27211 个剧本原文 TXT（简中/繁中/英/日/韩）
- **图片 / 音效在线加载**：有网回源并写 2 GB 磁盘缓存；断网用缓存，无缓存则降级为
  「图文暂时无法加载，正文可继续阅读」，不卡死
- **手机版界面重排**
  - 左侧竖栏收进汉堡抽屉（带遮罩、点项自动收起）
  - 顶部品牌名压成小字，章节标题做主标题
  - 阅读工具栏移到底部固定成一行，可横向滑动
  - 「纯文本 / 剧场图文」一键切换（记住选择）
  - 状态栏 / 导航栏颜色跟随页面主题
- **修了原站排版 bug**：章节末尾「本节完 + 自动跳转倒计时 + 上下节导航」三块被塞进
  同一个 flex 行，在 400px 宽度下互相挤压、被压成竖条，改为两行排布
- 权限仅 `INTERNET` + `ACCESS_NETWORK_STATE`

## 安装

1. 从 [Releases](../../releases/latest) 下载 `terra-library-v1.2.4-offline.apk`
2. 允许「安装未知来源应用」
3. 打开即用，首屏是书架

需要 Android 7.0 (API 24) 以上。

## 工作原理

```
WebView  https://terra.local/  ──shouldInterceptRequest──▶  APK assets/web/
                                       │
                                       ├─ 命中   → 直接返回（壳 / 剧情文本 / 字体）
                                       ├─ 未命中 → 回源 terra-library.pages.dev（磁盘缓存）
                                       └─ 失败   → 404，页面降级提示
```

保留 https 源是为了让 `module script`、`localStorage`、`crypto.subtle` 正常工作。

界面改动全部通过注入 `ui/ui.css` + `ui/ui.js` 实现，没有改动站点 bundle。
在 `/data/data/com.miskey.terra/files/` 放同名文件可覆盖，方便二次调试而不用重打包。

## 目录

```
AndroidManifest.xml          清单
src/com/miskey/terra/        唯一的 Activity（约 700 行 Java）
res/                         图标与字符串
ui/ui.css, ui/ui.js          UI 补丁（注入式）
docs/BUILD.md                构建说明（含站点数据结构分析）
```

## 署名

- 本站封装 · 离线打包：**小满 & miskey0319**
  - Telegram 频道：https://t.me/miskey319
  - Telegram：[@miskey0319](https://t.me/miskey0319)
- 原站作者 · 原文件提供：**bili_45520585709**（B站 UID 1789286578）
  - https://terra-library.pages.dev
- 剧情数据来源：ArknightsAssets/ArknightsGamedata、ArknightsAssets2、
  Kengxxiao、akgcc/arkdata、AECDICT、PRTS Wiki

## 声明

剧情文本、立绘、音频版权归 **鹰角网络（Hypergryph）** 所有。
本项目仅供个人离线阅读，不含商业用途，不售卖、不分发游戏素材。如有侵权请联系删除。
