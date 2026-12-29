<p align="center"><img src="docs/banner.png" alt="TapFetch: Linki bırak. Dosya senin."></p>

<p align="center">
  <a href="https://github.com/beratcemzengin/tapfetch/releases/latest"><img alt="Son sürüm" src="https://img.shields.io/github/v/release/beratcemzengin/tapfetch?label=s%C3%BCr%C3%BCm&color=2B4BFF"></a>
  <a href="https://github.com/beratcemzengin/tapfetch/actions/workflows/build-apk.yml"><img alt="Derleme durumu" src="https://img.shields.io/github/actions/workflow/status/beratcemzengin/tapfetch/build-apk.yml?branch=main&label=derleme"></a>
  <img alt="Android 10 ve üzeri" src="https://img.shields.io/badge/Android-10%2B-35E0A1">
  <img alt="Kotlin ve Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF">
</p>

<p align="center"><b>Türkçe</b> · <a href="README.en.md">English</a></p>

TapFetch, linkini verdiğiniz video, fotoğraf ve sesleri telefonunuzun **İndirilenler** klasörüne
kaydeden bir Android uygulamasıdır. Reklam, hesap ve takip yoktur; dosyalarınıza erişim izni istemez.

## İndir

**[En son APK'yı indir →](https://github.com/beratcemzengin/tapfetch/releases/latest)**

Sayfadaki `tapfetch-….apk` dosyasına dokunun ve açın. Android sorarsa tarayıcınıza uygulama yükleme
izni verin. Android 10 veya üzeri gerekir.

## Ekranlar

| Ana ekran | Koyu tema | Ayarlar |
| :---: | :---: | :---: |
| <img src="docs/ekran-ana.png" width="240" alt="Açık temada ana ekran ve süren bir indirme"> | <img src="docs/ekran-koyu.png" width="240" alt="Koyu temada ana ekran ve tamamlanan indirmeler"> | <img src="docs/ekran-ayarlar.png" width="240" alt="Çözümleme servisi ayarları"> |

## Nasıl kullanılır?

**Uygulamadan:** Linki kopyalayın, TapFetch'i açın, **Yapıştır ve indir**'e dokunun.

**Başka bir uygulamadan:** **Paylaş** → **TapFetch ile indir**. Uygulama açılmadan indirme başlar.

## Hangi linkler çalışır?

| Link | Çalışır mı? |
| --- | --- |
| YouTube videosu ve Shorts | ✅ 1080p'ye kadar, sesiyle birlikte |
| Instagram Reels ve videolu gönderi | ✅ Herkese açıksa |
| X (Twitter) videosu | ✅ Herkese açıksa |
| [yt-dlp'nin desteklediği](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md) diğer siteler | 🟡 Siteye göre değişir |
| Doğrudan dosya (`.mp4`, `.jpg`, `.png`, `.mp3` …) | ✅ Hemen |
| Instagram ve X'teki fotoğraflar | ❌ Yalnızca videolar |
| Gizli hesap, giriş isteyen veya DRM korumalı içerik | ❌ |

> [!NOTE]
> Siteler sık değişir ve bazen "bot olmadığını doğrula" kontrolü çıkarır. TapFetch bunu atlatmaya
> çalışmaz; daha sonra veya başka bir ağda yeniden deneyin. Uzun videolarda
> başka uygulamaya geçebilirsiniz ama bitene kadar TapFetch'i son uygulamalardan kapatmayın.

## Özellikler

- **Canlı indirme listesi:** ilerleme, boyut, iptal, yeniden deneme, açma, paylaşma ve silme
- **Link tanıma:** yazdığınız linkin türünü indirmeden önce gösterir
- **Arka planda sürer:** başka uygulamaya geçebilirsiniz; bitince sistem bildirir
- **Açık ve koyu tema**, Türkçe ve İngilizce
- **Anlaşılır hatalar:** neyin olmadığını ve ne yapabileceğinizi söyler

## Gizlilik

- Tek izin `INTERNET`. Depolama, galeri ve bildirim izni istenmez.
- Pano yalnızca **Yapıştır**'a dokunduğunuzda okunur.
- Linkler doğrudan telefonunuzdan açılır; arada bir TapFetch sunucusu yoktur. Site, tarayıcıyla
  girdiğinizde olduğu gibi IP adresinizi görür.
- Hesabınıza giriş yapılmaz, çerez kullanılmaz.
- yt-dlp ilk kullanımda ve sonra günde bir, kendi GitHub sayfasından güncellenir.

## Çözümleme servisi (isteğe bağlı)

TapFetch bunsuz çalışır. Kendi servisiniz varsa Instagram, YouTube ve X linkleri telefonda açılmak
yerine ona gönderilir.

Servisiniz tek bir istek türünü karşılamalıdır. Ayarlar'a adresi yazın (`/resolve` otomatik eklenir)
ve **Bağlantıyı dene**'ye dokunun.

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

| Alan | Kural |
| --- | --- |
| `directMediaUrl` | Zorunlu, `https`. Ek başlık veya çerez istememelidir. |
| `isDrmProtected` | Zorunlu. `true` ise veya alan yoksa indirilmez. |
| `mimeType` | `video/*`, `image/*` veya `audio/*`. Boşsa uzantıdan bulunur. |
| `fileName` | İsteğe bağlı. |

`401`, `403` ve `451` erişim reddi, `404` ve `410` bulunamadı, `429` istek sınırı olarak gösterilir.

## Nasıl çalışır?

```mermaid
flowchart LR
    A[Pano veya Paylaş] --> B{Link türü}
    B -->|Medya dosyası| E[Android DownloadManager]
    B -->|Sayfa| C[Telefondaki yt-dlp]
    C --> D[Görüntü ve sesi birleştir]
    D --> F[İndirilenler klasörü]
    E --> F
```

| Klasör | İçerik |
| --- | --- |
| [`data/`](app/src/main/java/app/tapfetch/data) | Link tanıma, yt-dlp, birleştirme, indirme, ayarlar |
| [`ui/`](app/src/main/java/app/tapfetch/ui) | Compose ekranları ve ViewModel'ler |
| [`test/`](app/src/test/java/app/tapfetch) | Birim testleri |

## Geliştirme

JDK 17+ ve Android SDK ile:

```bash
./gradlew assembleDebug        # APK
./gradlew testDebugUnitTest    # testler
```

Emülatörde denemek için `-PemulatorAbi` ekleyin.

`main` dalına her `push`, GitHub Actions'ta yeni bir APK derler ve Releases'ta yayınlar.
APK'lar debug anahtarıyla imzalanır ve anahtar her derlemede değişir; yeni sürümü kurmadan önce
eskisini kaldırın.

## Sorumlu kullanım

Yalnızca size ait olan veya indirme izniniz bulunan içerikleri indirin. YouTube, Instagram ve X'in
kullanım koşulları izinsiz indirmeyi yasaklayabilir; sorumluluk kullanıcıdadır. TapFetch bu
şirketlerle bağlantılı değildir.

## Lisans

[GPL-3.0](LICENSE). Uygulama, aynı lisanslı
[youtubedl-android](https://github.com/yausername/youtubedl-android) kitaplığını ve
[yt-dlp](https://github.com/yt-dlp/yt-dlp)'yi kullanır.
