# Hollow Purple — Six-Stage Visual Update

## Tasarım referansı

`docs/design_reference/HollowPurple_Six_Stage_Concept.png` altı aşamalı görsel storyboard'dur. Bu görsel oyun içinde düz bir billboard olarak kullanılmaz; aynı kompozisyon özel 3B dünya geometrisiyle yeniden oluşturulur.

## Oyun içi zaman çizelgesi

| Aşama | Tick aralığı | Görsel |
|---|---:|---|
| 1 — Blue | 0–89 | Mavi çekim küresi, üç boyutlu orbit halkaları ve içe kıvrılan enerji iplikleri |
| 2 — Red | 90–179 | Kırmızı itme küresi; ayrı kamera açısı ve ayrı enerji ritmi |
| 3 — Birleşme | 180–279 | Kaynak kürelerin merkeze kapanması, iki renkli enerji akışı ve mor-beyaz çekirdek |
| 4 — Mor küre | 280–419 | Yoğun hacimli küre, farklı düzlemlerde dönen dört halka ve yüzey arkları |
| 5 — Hareket | 420–559 | Sabit boyutlu 3B mermi, kısa bağlı kuyruk, sunucuyla aynı 139 tick yol eğrisi |
| 6 — Çarpışma | 560–699 | Mor-beyaz merkez, üç genişleyen enerji kabuğu, radyal arklar ve zemin şok halkası |

## Oynanış senkronizasyonu

- Sunucu tarafındaki mermi çarpışması ve hasar sistemi korunmuştur.
- Mermi yarıçapı, swept-sphere duvar kontrolü, hedef görüş hattı ve hedef başına tek hasar mantığı değiştirilmemiştir.
- 66 blok menzil ve 2.42 blok mermi yarıçapı korunmuştur.
- Yolculuk 34 tick yerine 139 tick olarak yavaşlatılmıştır; sunucu ve istemci aynı smoothstep eğrisini kullanır.
- Blok temizleme işi hâlâ ilerleyen mermi cephesini takip eder; yüklenmemiş chunk zorla yüklenmez.
- HOLLOW_DAMAGE ve HOLLOW_TERRAIN_ENABLED config değerleri değiştirilmemiştir.
- Toplam yetenek süresi 700 tick (35 saniye) olarak korunmuştur.
- Ağ protokol sürümü 15'e yükseltilmiştir; altı aşamayı bilmeyen eski istemcilerle yanlış stage yorumu yapılmaz.

## Değiştirilen temel dosyalar

- `client/HollowPurpleRenderer.java`
- `client/HollowPurpleVfx.java`
- `client/HollowPurpleCinematicCamera.java`
- `ultimate/HollowPurpleManager.java`
- `network/ModNetwork.java`

## Otomatik kontroller

- JSON kaynaklarının parse edilmesi.
- PNG dosyalarının okunması.
- Java dosyalarında parser/sözdizimi taraması.
- Stage sınırlarının 700 tick içinde sıralı ve çakışmasız olduğunun kontrolü.
- Sunucu ve istemci mermi süresinin 139 tick olduğunun kontrolü.
- Hasar config ve çarpışma sabitlerinin değişmediğinin kontrolü.

Forge/Gradle derlemesi ve Minecraft oyun içi testi bu ortamda yapılmamıştır. Oyunda özellikle aşamalar arasındaki kamera geçişi, küre hareket hızı, duvara çarpma ve final patlama görünümü kontrol edilmelidir.

## Teslim kontrol notu

Bu güncelleme mevcut proje kaynaklarının üzerine işlendi; eski mod özellikleri/registry/keybind dosyaları silinmedi. Görsel storyboard `docs/design_reference` altında proje referansı olarak da saklanır. Oyun içi görsel, tek bir storyboard resmiyle kaplanmış düz billboard değildir; renderer altı aşamanın geometrisini dünya içinde üretir.
