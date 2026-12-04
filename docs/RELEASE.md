# 发版

发版全部走 GitHub Actions，不再本地打包。

## 一次发版

1. 改 `app/build.gradle.kts` 里的 `versionCode`（+1）和 `versionName`，提交并推送到 main，提交信息写「发布 x.y.z」。
2. 到仓库 Actions → Release → Run workflow，分支选 main。version 留空时读取 `app/build.gradle.kts`，填写时会校验两处版本一致。
3. 等跑完：JVM 回归、宿主集成测试、两版宿主 DEX 检查、打包、签名、建 tag `vx.y.z` 和 Release。
4. 检查 Release 页面：附件有 `FizzFade-x.y.z.apk`、`QishuiMusic-21.8.0.apk`、`SHA256SUMS`。

## 签名

- 在仓库的 Actions Secrets 配置 `FIZZFADE_KEYSTORE_BASE64`、`FIZZFADE_KEYSTORE_PASSWORD` 和 `FIZZFADE_KEY_ALIAS`。密钥与密钥库的密码有区别时，再配置 `FIZZFADE_KEY_PASSWORD`。
- 工作流用 `RELEASE_CERT_SHA256` 校验签名。更换证书时同步更新指纹，并在发布说明里写明受影响的旧版需要先卸载再安装。
- 证书本身不要进仓库、不要贴到聊天记录里。

## Release notes

每次发版可在 `docs/releases/x.y.z.md` 写发布说明。没有对应文件时，GitHub 会生成发布说明。
