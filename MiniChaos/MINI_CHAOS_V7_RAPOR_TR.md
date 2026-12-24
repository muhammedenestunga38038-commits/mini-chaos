# Mini Chaos V7 raporu

## Yapılanlar
- Shader: `client/vfx` hattı (sahne rengi + derinlik kopyası, HDR, bloom, yetenek başına shader, yedek görünüm). Kaynak: `tools/build_vfx_shaders.py`.
- Sinema: tek yönetmen (`client/cinematic`), ortak zaman çizelgesi, ölüm/çıkış/boyut değişiminde kamera geri verilir.
- Hollow Purple: sekiz aşama (`ability/HollowPurpleTimeline`), 23 sn, fırlatma 14. saniyede, uçuş 3,2 sn; sarmal füzyon, halkalar, son gerilim. 66 blok menzil, 2,42 yarıçap ve hasar aynı.
- Cosmic Atomic: yeni kılıç, yeni sinema; yıkım yarıçapı (en çok 100), tick ve toplam blok bütçeleri ayarlanabilir; kırılamaz bloklar, kaplar ve korumalı alan atlanır; yalnızca yüklü chunk; dalgayla eş ilerler.
- Blade Works: 5 salvo x 3 kılıç, toplam hasar aynı; her kılıç kendi portalından çıkar, kısa bekler; rünler; 42 süs kılıcı kalır; 3 yeni sentez ses.
- Muyi: 1,25 blok; çiçek tokalar, tavşan terlik, göz kırpma; üst blok doluysa yerleştirilemez.
- Ağ: her aktivasyonun kimliği var, eski/yinelenen paketler reddedilir.

## Silinenler
Eski Hollow Purple ve Atomic renderer/shader'ları ve üç ayrı kamera sınıfı.

## Davranış değişiklikleri
Hollow Purple daha hızlı; Blade Works 25 yerine 15 kılıç (kılıç başı hasar arttı); Atomic artık her bloğu silmiyor.

## Denetlenenler
- Efekt shader'ları WebGL2'de derlendi ve test sahnesinde çizildi (oyunun kendisinde değil).
- JSON dosyaları geçerli; Java'da eksik kütüphane dışında javac hatası yok.

## Denetlenemeyenler / sınırlar
- **Gradle derlemesi yapılmadı** ve oyun içi test yok. `.github/workflows/build.yml` GitHub'da derler.
- `gradle-wrapper.jar` ve `gradlew` dosyaları eklenemedi; workflow bunları üretip indirilebilir çıktı olarak verir.
- Peluş shader'ı (`shaders/core/plush`) hiç derlenmedi.
- Eldeki/envanterdeki peluş duruşları oyunda doğrulanmadı.
- Fabric/NeoForge portu yok. Iris/Oculus paketleriyle uyum denenmedi.
- Atomic yıkımı varsayılan bütçeyle (256 blok/tick) görsel dalgadan geride kalır ve dakikalar sürebilir.
