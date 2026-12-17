# CaptionAI
Otomatik altyazı video editörü (Kotlin, Compose, Media3, Whisper).

## Telefondan GitHub'a yükleme
1. github.com'da yeni boş repo aç (Add file > Upload files ile bu zip'i yükleyebilirsin).
2. Repo'da `.github/workflows/unpack.yml` ve `.github/workflows/build.yml` dosyalarını web editörüyle (Add file > Create new file) elle oluştur, içeriğini zip'teki dosyalardan yapıştır.
3. `CaptionAI.zip` dosyasını repo köküne yükle (Add file > Upload files). unpack workflow'u zip'i açar.
4. Actions > "Build Debug APK" > Run workflow. Bitince run sayfasında Artifacts > CaptionAI-debug-apk indir, zip'ten APK'yı çıkarıp kur.
5. Uygulamada Ayarlar'dan OpenAI API anahtarını gir.
