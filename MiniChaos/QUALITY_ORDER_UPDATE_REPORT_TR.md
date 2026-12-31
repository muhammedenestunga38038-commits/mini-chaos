# Mini Chaos — Kalite Sırası Uygulaması

**Temel kaynak:** `MiniChaos_Muichiro_HollowPurple_TrueFix.zip`  
**Hedef:** Minecraft Forge 1.20.1 / Java 17 / Mod ID `mini_chaos`

Bu paket, önceki değerlendirmede önerilen sırayı kaynak kod seviyesinde uygular. Bu bir oyun içi test edilmiş veya Forge tarafından derlenmiş sürüm değildir.

## 1. Muichiro peluşu — yeni hiyerarşik model

Değiştirilen dosyalar:
- `client/MuichiroPlushModel.java`
- `client/MuichiroPlushRenderer.java`
- `block/MuichiroPlushBlock.java`
- `block/MuichiroPlushBlockEntity.java`
- `textures/entity/muichiro_plush_fleece.png`

Model; pelvis, gövde, kafa, iki kol, ön/yan/arka saç parçaları için ayrı pivotlar kullanır. Renderer; yumuşak köşeli superellipsoid kumaş mesh'leri, ayrı perçem tutamları, yan ve arka saç katmanları, turkuaz uç geçişleri, çiçek tokaları, ayrı oturur bacak/ayak geometrisi, üniforma, yaka ve düğmeler çizer.

Dünya, GUI, sabit sergileme, yere bırakma, birinci/üçüncü şahıs sağ/sol el bağlamları için ayrı dönüşüm/ölçek ayarları vardır. Yüz dokuları 512×512 RGBA; fleece dokusu 512×512 RGBA'dır. Tüm mesh çizimlerinde `OverlayTexture.NO_OVERLAY` kullanılır ve özel render giriş/çıkışında shader rengi nötr beyaza sıfırlanır. Blok şekli tek, daha tutarlı bir VoxelShape olarak düzenlenmiştir.

**Sınır:** Model Blender/Blockbench dışa aktarımı değildir; Java renderer içinde üretilen prosedürel 3B mesh ve pivot hiyerarşisidir. Minecraft içinde görünüşü, oturuşu ve eldeki pozları bu ortamda doğrulanmadı.

## 2. Hollow Purple — tek altı aşamalı render hattı

- Kaynakta yalnızca `HollowPurpleSixStageRenderer` dünya renderer'ı bulunur; eski `HollowPurpleRenderer` sınıfı veya ikinci bir eski animasyon renderer'ı yoktur.
- Blue, Red, birleşme, tamamlanmış küre, uçuş ve çarpışma/sonrası aşamaları bu tek renderer üzerinden çizilir.
- `hollow_purple.fsh` shader'ı beş oktavlı FBM/domain-warp plazma, Fresnel kenar ışığı, seyrek enerji damarları ve kontrollü beyaz-lila iç parlama ile yenilenmiştir.
- Mermi hareketi, çarpışma, hedefe bir defalık hasar, menzil ve blok etkileşimi sunucu taraflı `HollowPurpleManager` içinde kalır.

**Sınır:** Shader GPU üzerinde derlenmedi; gerçek volumetrik ışık veya ray tracing iddiası yoktur. Görsel etki katmanlı 3B mesh ve prosedürel yüzey shader'ıdır.

## 3. Cosmic Atomic — tüm saldırı zaman çizgisi

Değiştirilen dosyalar:
- `client/AtomicRenderer.java`
- `client/AtomicCinematicCamera.java`
- `shaders/core/atomic_energy.fsh`

Şarj sırasında göğüs çekirdeğine yaklaşan üç eğik orbital bant, sekiz yakınsayan enerji hattı ve sıkışma halkası eklendi. Salımın ilk 28 tick'inde ilk şok halkaları açılır; son şarj mühürleri ilk 24 salım tick'i boyunca kontrollü biçimde kaybolur. Artçı sahnede kalan enerji yayları ayrı ayrı küçülerek söner. Kamera geri dönüşü easing ile 24 tick'e yayıldı.

`AtomicManager.java` değiştirilmedi. Mevcut 10 saniyelik sürekli hasar düzeni (20 darbe, 10 tick aralık) ve sunucu taraflı dünya etkileşimi korunmuştur.

## 4. Unlimited Blade Works — mekanikler korunarak görsel iyileştirme

Yalnızca `client/UnlimitedBladeWorksRenderer.java` değiştirildi. Altın portal açıklığına ters yönlerde dönen iki iç halka, sekiz radyal kapı çizgisi ve kılıcın gerçek uçuş yönüne bakan kısa çıkış parlaması eklendi.

`UnlimitedBladeWorksManager.java`, saldırı paketleri, hasar/çarpışma kodu, 42 dekoratif kılıç ve mevcut 25 saldırı kılıcı (5×5, 74 temel hasar/kılıç = 1850 toplam) değiştirilmedi.

## Korunan kritik sistemler

Aşağıdaki dosyalar temel ZIP ile SHA-256 karşılaştırmasında değişmeden kaldı:
- `ultimate/UnlimitedBladeWorksManager.java`
- `ultimate/HollowPurpleManager.java`
- `ultimate/AtomicManager.java`
- `registry/MiniChaosConfig.java`
- `registry/MiniChaosClientConfig.java`
- `network/ModNetwork.java`
- `client/UnlimitedBladeWorksCinematicCamera.java`

## Otomatik kontroller

| Kontrol | Sonuç |
|---|---|
| Kaynak Java dosyası sayısı | 48 |
| JSON dosyaları | 10/10 parse edildi |
| PNG dosyaları | 10/10 decode/verify edildi |
| Peluş yüz dokuları | 3 × 512×512 RGBA |
| Peluş fleece dokusu | 512×512 RGBA |
| Hollow Purple shader program JSON ve `.vsh`/`.fsh` varlığı | Kontrol edildi |
| Atomic shader program JSON ve `.vsh`/`.fsh` varlığı | Kontrol edildi |
| Eski `HollowPurpleRenderer` sınıfı | Bulunmadı |
| Java parser taraması | 0 sözdizimi kalıbı hatası; aşağıdaki notu oku |
| Kritik sunucu manager/config dosyaları | SHA-256 ile değişmediği doğrulandı |
| ZIP bütünlük testi | Paketlemeden sonra çalıştırılacak/doğrulanacak |

### Java parser taraması hakkında

`javac -proc:none` tüm 48 kaynak dosyasına karşı çalıştırıldı. Sözdizimi türündeki tanı kalıpları bulunmadı. Ancak komutun tamamı başarılı derleme değildir: ortamda Minecraft/Forge/JOML bağımlılıkları bulunmadığı için çok sayıda `package ... does not exist` çözümleme hatası oluştu.

## Yapılmayan / doğrulanmayan testler

- Forge 1.20.1 gerçek Gradle derlemesi yapılmadı. Projede `gradlew` yok, sistemde Gradle yok ve yalnızca Java 21 yüklü; hedef toolchain Java 17.
- Mod JAR'ı üretilmedi.
- GLSL shader derleyicisi (glslangValidator/glslc) bulunmadığından shader derleme testi yapılmadı.
- Minecraft istemcisinde plush world/GUI/first-person/third-person görünüşü, Hollow Purple aşamaları, Atomic kamera ve UBW portal animasyonları test edilmedi.
- FPS, GPU yükü ve RTX 4070 üzerinde performans ölçümü yapılmadı.

Bu nedenle teslim bir **kaynak kod kalite güncellemesidir**; derlenmiş/oyun içinde doğrulanmış nihai sürüm olarak sunulmaz.
