# Mini Chaos V7.1 raporu

## Düzeltmeler ve teknik nedenleri
- **Hollow Purple ilerlemiyordu:** fırlatma yüksekliği 1,48, yarıçap 2,42. Alt örnekleme ışını (merkezin 2,03 altı) daha ilk adımda toprağa çarpıp mermiyi durduruyordu. Artık her tick süpürülen kapsüldeki kırılabilir bloklar silinip ilerleniyor; yalnızca merkez çizgideki kırılamaz blok durduruyor. Menzil sonunda yarıçap 10 krater, görsel patlamayla birlikte açılıyor.
- **Atomic'te eski/yeni karışması ve titreme (olası neden):** derleme hatanız depoda eski dosyaların kaldığını gösteriyor; eski renderer ve kameralar yenileriyle birlikte çalışırsa tam bu belirtileri verir. `build.gradle` artık bu dosyaları derlemeden önce siliyor.
- **Atomic beyaz patlama:** koyu çekirdek, düşük flaş (en çok 0,55), yumuşak omuzlu ton eşleme.
- **Atomic yıkım kuyruğu:** tick başına 6000 konum ve 15 ms bütçesi (ayarlanabilir); yıkım dalganın önüne geçmez.
- **Blade Works:** gökyüzü, dişliler, ufka kadar kılıç silüetleri ve çorak zemin shader'da; 42 ön plan kılıcı yeni, 7 tipte, metalik. Kamera tüm süre boyunca sürer; açılıştan sonra Shift ile kontrol geri alınır (sinema sürerken yürünemez).
- **Temizlik:** GL durumu aynen geri yüklenir, boşta kalan render hedefleri bırakılır, paket kesilirse efekt 10 sn sonra silinir.
- **Muyi:** dokunulmadı. Göz kapağı yalnızca açık göz için üretiliyor; kapalı göz hiç açılmaz.

## Performans (ölçülmedi)
Atomic zaman bütçesi, Hollow yıkımının küçük anlık parçalara bölünmesi, efekt yokken geçiş çalışmaması, ortam geçişinde bloom atlanması, boşta GPU belleğinin bırakılması.

## Korunanlar
Chaos Orb, yetenek seçimi, tuşlar, hasar ve bekleme süreleri, ağ paketleri, 15 saldırı kılıcı (toplam hasar aynı), sesler.

## Gerileme kontrol listesi
| Madde | Durum |
|---|---|
| Kamera Reality Marble sürerken bitmiyor | Kodda yapıldı, oyunda test edilmedi |
| Kamera/FOV/shader temizliği | Kodda yapıldı, test edilmedi |
| Tek Atomic sistemi | Kaynakta doğrulandı; depoda silme görevine bağlı |
| Atomic beyaz ekran | Test sahnesinde doğrulandı |
| Yıkım dalgayla eş | Kodda yapıldı; yavaş sunucuda geri kalabilir |
| Hollow ileri gider ve blok kırar | Neden bulundu, kod düzeltildi, oyunda test edilmedi |
| 42 süs + 15 saldırı kılıcı | Kaynakta doğrulandı |
| stageAgeTicks hatası | Kaynakta referans yok |
| Peluş değişmedi | Model ve doku dosyaları V7 ile aynı |
| Gradle derlemesi | **YAPILMADI** (bu ortamda Forge yok) |

## Bilinen sınırlar
- Gradle derlemesi ve oyun içi test yapılmadı; derleme çıktısı yok.
- Shader görüntüleri WebGL2 test sahnesinden. Peluş shader'ı hiç derlenmedi.
- Deponuzdaki HDR "BuildFix" değişikliklerini göremedim; V7.1'deki dosya onların yerine geçer.
- `gradlew` ve wrapper jar yok; workflow üretir.

## Eklenen dosyalar
- java/client/RealityMarbleSwords.java

## Silinen dosyalar
- yok

## Değişen dosyalar
- .github/workflows/build.yml
- build.gradle
- java/client/AtomicVfx.java
- java/client/ClientSetup.java
- java/client/HollowPurpleVfx.java
- java/client/UnlimitedBladeWorksRenderer.java
- java/client/UnlimitedBladeWorksVfx.java
- java/client/cinematic/CinematicScripts.java
- java/client/vfx/VfxLayers.java
- java/client/vfx/VfxPipeline.java
- java/registry/MiniChaosConfig.java
- java/ultimate/AtomicManager.java
- java/ultimate/HollowPurpleManager.java
- assets/shaders/core/vfx_atomic.fsh
- assets/shaders/core/vfx_blade.fsh
- assets/shaders/core/vfx_final.fsh
- tools/build_vfx_shaders.py
