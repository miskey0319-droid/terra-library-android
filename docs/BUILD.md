# 构建说明

全程在 Android 手机（Termux + root）完成，不需要电脑。作者环境 Android 16 / aarch64。

## 依赖

- aapt2（Termux `pkg install aapt`）
- OpenJDK 17（`pkg install openjdk-17`）
- android.jar（API 34）
- r8.jar（`com.android.tools.r8.D8`，dl.google.com maven）
- zipalign、zip、uber-apk-signer

## 步骤

```sh
# 1. 编译资源
aapt2 compile --dir res -o out/res.zip
aapt2 link -o out/base.apk -I android.jar \
    --manifest AndroidManifest.xml -R out/res.zip --auto-add-overlay

# 2. 编译 Java
javac -source 8 -target 8 -bootclasspath android.jar -d out/classes \
    $(find src -name '*.java')

# 3. 转 dex
jar cf out/classes.jar -C out/classes .
java -cp r8.jar com.android.tools.r8.D8 \
    --min-api 24 --lib android.jar --output out/dex out/classes.jar

# 4. 组装（assets/web 放站点，assets/story 放剧情 txt）
cp out/base.apk out/app.apk
cd out && zip -X -0 app.apk classes.dex
zip -X -r app.apk ../assets

# 5. 对齐 + 签名
zipalign -f -p 4 out/app.apk out/app-aligned.apk
java -jar uber-apk-signer.jar -a out/app-aligned.apk -o out/signed
```

## 站点数据结构（踩坑记录）

- `index-*.js` 内有 **7463** 条动态 import 映射：`import('./xxx-<hash>.js')`
- 每个 `.js` 只有一行，是**指针**：`var e=`/assets/xxx-<hash>.json`;export{e as default};`
- 真实数据在对应 `.json`（5918 个，约 815 MB）
- 剧本原文在 GitHub `ArknightsAssets/ArknightsGamedata@ecca6444`，
  路径 `<lang>/gamedata/story/**/*.txt`，五语共 27211 个
- 图片/音频由站点 Cloudflare Function 代理：`/story-images/<sha256>.png`、
  `/story-audio/<sha256>.mp3`，全量约 9.9 GB，不适合离线内嵌
- 字体在 `/fonts/noto-serif-{sc,jp}/...-400-normal.woff2`，共 452 个分片

纯文本离线 = 站点壳 + 全部 js/json + 全部 story txt + 字体 ≈ 338 MB。

## 界面补丁

`ui/ui.css` + `ui/ui.js` 在 `onPageFinished` 时注入，靠 MutationObserver 反复挂载，
纯 DOM 层操作，不动 React 状态。要改样式直接改这两个文件，重启 App 即可。
