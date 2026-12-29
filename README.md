# Medya İndirici

Kotlin ve Jetpack Compose ile yazılmış, tek izni `INTERNET` olan medya indirme istemcisi
(minSdk 29, targetSdk 35). Dosyalar sistemin DownloadManager servisiyle `Downloads` klasörüne iner.

## APK alma (Android Studio gerekmez)

1. Projeyi bir GitHub deposuna gönderin. Her `push` bir derleme başlatır; elle başlatmak için
   **Actions → Build APK → Run workflow**.
2. Biten çalışmanın sayfasındaki **Artifacts** bölümünden `app-debug` dosyasını indirin.
   ZIP içindeki `app-debug.apk` dosyasını telefona kurun.

Her derleme yeni bir debug anahtarıyla imzalanır. Yeni sürüm "uygulama yüklenmedi" hatası verirse
önce eski sürümü kaldırın.

## Kullanım

- **Paylaş menüsü:** Başka bir uygulamada Paylaş → **Medyayı indir**.
- **Ana ekran:** Bağlantıyı kopyalayın, **Yapıştır ve İndir**'e dokunun.

| Bağlantı | Davranış |
| --- | --- |
| Doğrudan medya dosyası (`.mp4`, `.jpg`, `.png`, `.webp` vb.) | Hemen indirilir |
| Instagram, YouTube, X gönderisi | Ayarlar'daki Media Resolver API'ye sorulur |
| Diğerleri ve `http://` | Reddedilir |

## Media Resolver API

Uygulama bir API servisi içermez ve platformlara kendisi bağlanmaz. Ayarlar'a yetkili olduğunuz
servisin `https://` adresini girin; `/resolve` otomatik eklenir.

```http
POST /resolve
Content-Type: application/json
Authorization: Bearer <API anahtarı, girildiyse>

{ "url": "https://x.com/user/status/123" }
```

```json
{
  "directMediaUrl": "https://cdn.example.com/video.mp4",
  "fileName": "video.mp4",
  "mimeType": "video/mp4",
  "isDrmProtected": false
}
```

- `directMediaUrl` (`https`) ve `isDrmProtected` zorunludur. `isDrmProtected` eksikse veya `true`
  ise indirme yapılmaz.
- `mimeType`, `video/*`, `image/*` veya `audio/*` olmalıdır. Boşsa dosya uzantısından belirlenir.
- `directMediaUrl` ek başlık veya çerez gerektirmemelidir; DownloadManager'a olduğu gibi verilir.
- `401`, `403`, `451` erişim reddi; `404`, `410` bulunamadı; `429` istek sınırı olarak gösterilir.

## Yerel derleme

JDK 17+ ve Android SDK ile: `./gradlew assembleDebug`. Testler: `./gradlew testDebugUnitTest`.
