# 构建、测试与签名

[返回项目首页](../README.md)

## 环境要求

使用 Ubuntu 24.04 **ARM64 / aarch64**、OpenJDK 17 和 Python 3.12。构建工具来自 Ubuntu 的 `universe` 软件源和 Rust 1.85.0 官方发行包。首次准备环境需要联网，建议预留 4 GB 空间。在 Linux 文件系统中构建，不要直接在 Android 的共享下载目录中运行脚本：该目录可能不支持执行文件或符号链接。

```bash
uname -m          # 预期为 aarch64
sudo apt-get update
sudo apt-get install -y openjdk-17-jdk-headless python3 curl ca-certificates zip unzip binutils
java -version
javac -version
```

如果已是 root，省略 `sudo`。若 `apt-cache show aapt` 找不到包，请检查是否启用了 `universe` 并更新软件包索引。

## 首次构建

在含有 `AndroidManifest.xml` 的项目根目录执行：

```bash
python3 scripts/prepare.py
python3 scripts/rust_setup.py
bash build.sh
```

1. `prepare.py` 从 APT 索引读取包路径和 SHA-256，下载并校验 Android 工具后解压到 `tools/`。它不会将这些包安装到系统目录。
2. `rust_setup.py` 获取 Rust 发行清单，校验并安装 ARM64 主机编译器及 Android 目标库到 `sdk/local/`。本项目通过 `rustc` 和 `rust-lld` 直接编译，不需要 Cargo 或 Gradle。
3. `build.sh` 调用 `scripts/native.sh`，执行 JNI、布局和句子解析测试，再通过 `javac`、`dx`、`aapt`、`zipalign` 和 `apksigner` 生成 APK。每次建立独立的 `build/run.XXXXXX/` 目录，**以最后打印的 `FlipMoment.apk` 为准**。不要分发中间产物 `plain.apk` 或 `ready.apk`。

工具准备完成后，重复构建只需 `bash build.sh`。也可以用 `FLIPMOMENT_RUSTC` 指向已准备好所需目标库的 `rustc` 可执行文件。

| Android ABI | Rust 目标 |
| --- | --- |
| `arm64-v8a` | `aarch64-linux-android` |
| `armeabi-v7a` | `armv7-linux-androideabi` |
| `x86_64` | `x86_64-linux-android` |
| `x86` | `i686-linux-android` |

版本信息以 [AndroidManifest.xml](../AndroidManifest.xml) 为准。当前最低 API 23、目标 API 34。脚本采用 Ubuntu 提供的 API 23 编译桩，非 Android Studio 标准 SDK 工程；构建成功不代表满足应用商店最新上架要求。

## 测试范围

- [NativeCheck.java](../tests/NativeCheck.java) 在 ARM64 主机 JVM 中直接加载本次编译的 Android ARM64 库，验证暂停/续计、跨日、旧版迁移、布局、字号、轮播、模糊及顶栏同步隐藏。其他三种 ABI 只做交叉编译、JNI 符号与 ELF 对齐检查。
- [QuoteCheck.java](../tests/QuoteCheck.java) 默认检查正常和异常 JSON，不访问外部服务。若要同时请求真实接口，执行 `LIVE_QUOTE_TEST=1 bash build.sh`，这时服务不可用可能导致测试失败。
- 上述检查不能代替实机测试。发布前建议在手机和平板上切换方向，检查 5 秒顶栏、暂停后显隐计时区、导入壁纸、断网回退和旧版本覆盖安装。

## 签名与更新

首次执行 `bash build.sh` 时，如果未指定外部签名且 `.sign/` 不存在，会在 `.sign/` 中生成 `signing.p12` 和 `pass`。它们仅供本地使用。**请单独安全备份，不要上传仓库、Issue、构建日志或 Release。**

已有发布签名的维护者可以使用项目目录以外的私有文件夹，文件名仍为 `signing.p12` 和 `pass`，后者为单行密码文件：

```bash
FLIPMOMENT_SIGN_DIR="$HOME/.config/flipmoment/signing" bash build.sh
```

显式指定的目录缺少签名材料时，脚本会报错，不会生成替代密钥。要给已有用户提供更新，必须使用原签名和相同包名，并提高 `android:versionCode`。新密钥签名的测试包请在独立测试设备或用户环境中安装，避免卸载现有应用造成数据丢失。

## 首次推送到 GitHub

在 GitHub 新建**空仓库**，不要让网站另外生成 README。解压项目，进入其根目录后检查文件，再执行：

```bash
git init -b main
git add .gitignore .gitattributes README.md AndroidManifest.xml build.sh \
  assets bridge docs res rust scripts tests
git diff --cached --stat
git diff --cached --name-only
```

确认不含签名文件、私人照片、工具缓存或编译产物后，将下面的地址换成自己的空仓库地址：

```bash
git commit -m "Import FlipMoment 2.8"
git remote add origin https://github.com/YOUR_NAME/FlipMoment.git
git push -u origin main
```

如果远端已有提交，请先克隆并合并，不要强制推送。APK 建议作为 GitHub Release 附件单独上传。应用代码的授权方式由仓库所有者决定；未选定许可证前，不要将字体的 OFL 当作整个项目的授权。
