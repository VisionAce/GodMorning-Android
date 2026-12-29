# 設定 Google Drive 備份與同步

GodMorning 透過 Google Play 服務讓使用者授權 `https://www.googleapis.com/auth/drive.appdata`。筆記、原文摘錄、畫重點與刪除紀錄儲存在使用者自己的 Drive 專用空間。同步時保留較新的版本。App 在回到前景或儲存變更後會直接嘗試同步。離線時會排入重試，背景另有 30 分鐘的定期排程，實際執行時間由 Android 安排。

這個功能只需要 Google Cloud 的 Drive API 和 Android OAuth 用戶端。App 直接呼叫 Drive API，OAuth 用戶端依套件名稱與簽章辨識 App。Drive 同步沿用 Android 的筆記資料，iOS 的 iCloud 筆記可先匯出備份，再於 Android 匯入。 [Drive 專用空間](https://developers.google.com/workspace/drive/api/guides/appdata) · [Android 授權](https://developer.android.com/identity/authorization)

## 1. 啟用 Google Drive API

1. 開啟 [Google Cloud Console](https://console.cloud.google.com/)，選擇要用於這個 App 的專案。
2. 前往「API 和服務 → 程式庫」，搜尋 **Google Drive API** 並按「啟用」。[Google Drive API 程式庫](https://console.cloud.google.com/apis/library/drive.googleapis.com)
3. 將下面各個簽章對應的 Android OAuth 用戶端建立在你要用於該環境的 Google Cloud 專案。

## 2. 設定 Google 授權畫面

1. 前往 [Google Auth Platform](https://console.cloud.google.com/auth/overview)，在 **Branding** 填寫 App 名稱、支援電子郵件及開發者聯絡資訊。準備發佈時補齊 App 首頁和隱私權政策網址。
2. 在 **Audience** 選 **External**，讓個人 Gmail 帳號可以授權。測試階段保留 **Testing**，在 **Test users** 加入你要用來測試的 Google 帳號。
3. 在 **Data Access** 新增範圍 `https://www.googleapis.com/auth/drive.appdata`，儲存後確認範圍出現在清單裡。 [Google 授權畫面設定](https://developers.google.com/workspace/guides/configure-oauth-consent) · [Drive 授權範圍](https://developers.google.com/workspace/drive/api/guides/api-specific-auth)

## 3. 建立 Android Studio 測試用的 Android OAuth 用戶端

1. 在專案根目錄執行下列指令，找到 **Variant: debug** 的 **SHA1**。也可以在 Android Studio 的 Gradle 面板執行 **signingReport**。

   ```sh
   ./gradlew :app:signingReport
   ```

2. 這台 Mac 目前的 debug SHA-1 是 `EE:4A:17:F0:D9:39:BB:C7:5F:67:39:EA:80:CD:AF:07:45:D9:21:52`。換電腦或改用其他簽章時，請以實際安裝的 APK 指紋為準。
3. 到 [Google Auth Platform → Clients](https://console.cloud.google.com/auth/clients)，選 **Create client → Android**。名稱可填 **GodMorning Debug**，套件名稱填 **com.cxd.godmorning**，簽章欄填上一步的 SHA-1。
4. 安裝 debug APK，使用有 Google Play 服務的手機或 Google Play 模擬器。登入已加入測試名單的 Google 帳號，進入「設定 → Google Drive 備份與同步 → 連結 Google Drive」。授權後新增一則筆記，按「立即同步」，確認出現「已同步」。在第二台裝置授權同一個帳號，再確認可以取回這則筆記。 [Android OAuth 用戶端設定](https://developer.android.com/identity/authorization) · [Android 簽章報告](https://developer.android.com/studio/publish/app-signing#signing-report)

## 4. 設定 Google Play 正式簽章與發佈

1. 在 Android Studio 選 **Build → Generate Signed Bundle / APK → Android App Bundle**，用你的上傳金鑰產生 **release** 的 AAB。若是更新已發佈的 App，先確認 `versionCode` 大於 Play Console 已使用的版本。
2. 在 Play Console 上傳到 **Internal testing**。進入 **App integrity → App signing**，複製 **App signing key certificate** 的 SHA-1。這是 Google Play 發到裝置上時使用的簽章。若是自行側載 release APK，請使用那份 APK 實際簽章的 SHA-1。
3. 回到 Google Auth Platform 的 **Clients**，新增另一個 Android 用戶端 **GodMorning Play**。套件名稱同樣填 **com.cxd.godmorning**，SHA-1 填上一步的 Play App Signing 指紋。
4. 從 Play 的內部測試連結安裝，使用允許的 Google 帳號驗證授權、上傳、另一台裝置取回與刪除同步。Play 安裝版與 Android Studio 的 debug 版簽章不同，同一台裝置若已有不同簽章的版本，請先匯出本機筆記或用另一台測試裝置。
5. 準備提供給正式使用者時，在 Google Auth Platform 的 **Audience** 將外部 OAuth App 發佈到 **Production**，並依控制台要求完成品牌或應用程式驗證。最後在 Play Console 提交正式版本。 [Android App 簽署](https://developer.android.com/studio/publish/app-signing) · [上傳 App Bundle](https://developer.android.com/studio/publish/upload-bundle) · [OAuth 發佈狀態](https://developers.google.com/identity/protocols/oauth2/production-readiness/overview)
