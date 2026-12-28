<div align="center">

<img src="src/main/resources/assets/jukepad/icon.png" width="96" alt="">

# JukePad

[Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) için soundpad.<br>
Bir pad'e tıkla, yanındaki herkes duysun.

Minecraft 26.3 ve 26.4.1 · Fabric · sadece istemci

[English](README.md) | **Türkçe**

</div>

![İki ses çalarken JukePad menüsü](docs/menu-tr.png)

## Neler yapıyor

- **Pad'ler.** `sounds` klasöründeki her mp3 ve wav dosyası bir pad. Tıklayınca çalar, bir daha tıklayınca durur. Ses ilerledikçe pad dolar.
- **Donma yok.** Dosya çalarken okunur, uzun bir şarkı bile oyunu durdurmadan başlar.
- **İndirme.** YouTube, Spotify, SoundCloud, TikTok ya da [yt-dlp](https://github.com/yt-dlp/yt-dlp)'nin bildiği başka bir siteden link yapıştır. Şarkının adını yazman da yeter.
- **Canlı yayın.** Spotify'da, tarayıcıda ya da bilgisayarın tamamında çalan sesi doğrudan sesli sohbete verir, ses seviyesini de dengeler. Sadece Windows 10 ve 11.
- **Ses çarkı.** Tuşu basılı tut, sesi göster, bırak.
- **Kendi tuşların.** Bir sese tek tuş ya da birlikte basılan birkaç tuş ver. Ses seviyesi, döngü, renk ve ad her ses için ayrı.
- **Türkçe ve İngilizce.** Oyunun dilini izler, istersen menüden sen seçersin.

| Sesi düzenle | Ses çarkı |
| --- | --- |
| ![Düzenlemek için açılmış bir ses](docs/sound-tr.png) | ![Ses çarkı](docs/wheel-tr.png) |

## Kurulum

1. [Fabric Loader](https://fabricmc.net/use/installer/), [Fabric API](https://modrinth.com/mod/fabric-api) ve [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) kur.
2. Minecraft sürümüne uyan JukePad jar'ını `mods` klasörüne at.
3. Simple Voice Chat olan bir sunucuya gir ve `Y` tuşuna bas.

Sunucuda JukePad olması gerekmez.

## Tuşlar

| Tuş | Ne yapar |
| --- | --- |
| `Y` | Menüyü açar |
| `B` (basılı tut) | Ses çarkı |
| atanmamış | Canlı yayını açar veya kapatır |
| atanmamış | Hepsini durdurur |

Hepsi oyunun Kontroller ekranından değişir.

Menüde sol tık sesi çalar, sağ tık düzenler. mp3 ve wav dosyalarını eklemek için pencereye sürükle. `Ctrl` + `V` kopyaladığın linki doğrudan kutuya koyar.

## Bilmekte fayda var

- **Spotify linkleri** Spotify'ın kendisinden inmez. JukePad şarkının adını ve süresini okur, aynı kaydı YouTube'dan indirir.
- **Bir link, bir ses.** Listeler ve albümler inmez. YouTube mix linki, mix'in kurulduğu şarkıyı indirir.
- **yt-dlp** (yaklaşık 25 MB) ilk indirmede resmi GitHub sayfasından gelir, yayımlanan SHA-256 değeriyle kontrol edilir ve güncel tutulur.
- **Bazı siteler** için bilgisayarında [ffmpeg](https://ffmpeg.org) kurulu olmalı. YouTube için gerekmez.
- **Bilgisayardan canlı yayın** oyun dışındaki her sesi gönderir. Discord görüşmesindeysen o konuşma da gider.
- **Dosyaların** yerinde kalır: sesler `sounds` klasöründe, ayarlar `config/jukepad` içinde.

## Kendin derle

Java 25 gerekir.

```sh
./gradlew build                # Minecraft 26.3
./gradlew build -Pmc=26.4.1    # Minecraft 26.4.1
```

Jar dosyası `build/<sürüm>/libs` içine çıkar.

Menü oyun açılmadan da çizilebilir, yukarıdaki resimler böyle çıkıyor:

```sh
./gradlew test --tests "*ReadmePictures" -Ppreview=docs
```

<details>
<summary>Ne nerede</summary>

| Paket | İçinde ne var |
| --- | --- |
| `audio` | Sesleri okuma, dönüştürme ve karıştırma |
| `library` | `sounds` klasörü ve dalga şekilleri |
| `download` | Linkler, Spotify sayfaları, yt-dlp ve mp3 yapma |
| `live` | Windows'tan ses yakalama |
| `voice` | Simple Voice Chat bağlantısı |
| `input` | Birlikte basılan tuşlar |
| `ui` | Menü, çark ve oyun içi gösterge; oyunun hiçbir sınıfını kullanmaz |
| `mc`, `mixin` | Minecraft bağlantısı |
| `compat` | Sürümler arasında değişenler, `src/mc26.3` ve `src/mc26.4` içinde |

Menünün harflerini ve simgelerini `tools/Assets.java` çizer.

</details>

## Lisans

Copyright (c) 2026 NullMan. Tüm hakları saklıdır, bkz. [LICENSE](LICENSE).

JukePad'de [Geist](https://github.com/vercel/geist-font) yazı tipi (OFL 1.1), [Lucide](https://lucide.dev) simgeleri (ISC) ve [JLayer](https://github.com/libgdx/jlayer-gdx) (LGPL 2.1) kullanılır. Mojang, Spotify ve YouTube ile bir bağı yoktur.
