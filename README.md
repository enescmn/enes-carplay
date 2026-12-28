# Enes CarPlay

POCO X3 NFC gibi Android telefonları araç ekranı olarak hazırlayan Türkçe başlangıç uygulaması.
Telefonu denetler ve ayrı kurulan resmi [DiPlay](https://github.com/shihabal3amri/DiPlay) uygulamasını açar.

**Tek başına CarPlay alıcısı değildir.** CarPlay görüntüsü, sesi ve dokunmatiği DiPlay'e aittir.

## Neden DiPlay ayrı kuruluyor?

iPhone, CarPlay'i yalnızca MFi kimliği doğrulanan bir alıcıyla açar. DiPlay'in kaynak kodunda bu kimlik yoktur.
Resmi APK'da, geliştiricisinin açık bir firmware'den çıkardığını belirttiği bir sertifika ve özel anahtar bulunur.
Bu depo o anahtarı içermez, kopyalamaz ve dağıtmaz. DiPlay APK'sı da burada barındırılmaz.

## Derleme

JDK 21 ve Android SDK 36 gerekir.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

`v*` etiketi gönderildiğinde GitHub Actions imzalı APK'yı derler ve Releases'e yükler.

## Lisans

GPL-3.0, bkz. [LICENSE](LICENSE). Gradle wrapper dosyaları Apache-2.0 lisanslıdır.
Apple, CarPlay ve iPhone, Apple Inc. markalarıdır. Bu proje Apple veya DiPlay ile bağlantılı değildir.
