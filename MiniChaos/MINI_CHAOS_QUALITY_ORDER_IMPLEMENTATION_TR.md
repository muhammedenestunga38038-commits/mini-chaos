# Mini Chaos — Quality Order Implementation

**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`

Bu paket, `MiniChaos_Quality_Order_Complete.zip` tabanındaki kaynaklara dört kalite alanında hedefli güncelleme uygular. Sunucu tarafındaki saldırı/hasar yöneticileri ve temel ayar dosyaları korunmuştur.

## 1. Muichiro plush

- Renderer, yüzey türüne göre ayrı UV dokular kullanacak şekilde güncellendi: fleece, hair satin, uniform twill, skin velour.
- Dört yeni yüzey dokusu 1024×1024 çözünürlüktedir. Açık göz, blink ve smile yüz dokuları da 1024×1024'e çıkarılmıştır.
- Eski boncuk/katman hissi veren saç elipsoidlerinin yerine 22 uzunlamasına × 14 çevresel örneklemeli sürekli, daralan UV saç kilitleri kullanılır.
- Ön perçemler, iki yandaki üçer kilit ve yedi arka kilit ayrı eğrilerle üretilir. Yan/arka kilitlerde lacivertten turkuaz ve mint uçlara geçiş vertex rengiyle yapılır.
- Kafa, gövde, kollar ve saç pivotları `MuichiroPlushModel` rig'i üzerinden ayrı animasyon alır. Nefes, kafa hareketi, saç salınımı, blink ve smile zamanlamaları korunmuştur.
- Dünya görünümü ve GUI/FIXED/GROUND/1P/3P sağ-sol el görünümleri için ayrı dönüş/ölçekler korunup ayarlanmıştır.
- Tüm özel vertex yollarında `OverlayTexture.NO_OVERLAY` kullanılır; önceki kırmızı hasar-overlay görünümünün tekrar oluşmaması hedeflenir.

**Modelleme sınırı:** Runtime model, Minecraft renderer içinde özel UV'li mesh'lerle oluşturulur. Bu paket Blender/Blockbench'ten içe aktarılan bağımsız bir `.bbmodel`/`.obj` runtime modeli içermez. Kafa/gövde ana hacimleri hâlâ yuvarlatılmış superellipsoid mesh'lerdir; saç kilitleri ise sürekli tüp mesh'leridir. Bu nedenle bunu tam artist-authored Blockbench modeli olarak tanımlamıyoruz.

## 2. Hollow Purple

- Mevcut tek altı-aşamalı renderer korunmuştur: Blue, Red, convergence, formed sphere, travel, impact.
- Kürenin dış/orta/iç katmanları ve dört dönen halka mevcut 3B geometri üzerinde tutulur; uçuş kuyruğu kısaltılmış ve inceltilmiştir.
- Fragment shader 6 oktavlı FBM, çapraz domain warp, yüzey enerji damarları, Fresnel kenar parlaması ve iç çekirdek parlaklığıyla yenilenmiştir.
- Shader hacimsel görünüm taklidi üretir; gerçek ray tracing veya gerçek ray-marched volumetric scattering değildir.
- Sunucu tarafındaki `HollowPurpleManager` değişmedi; menzil, hasar, çarpışma ve tek saldırıda hedef başına hasar davranışına dokunulmadı.

## 3. Cosmic Atomic

- `atomic_energy.fsh` 6 oktavlı FBM, iki çapraz domain warp, spiral filament, ince enerji damarları ve çekirdek Fresnel parlamasıyla güncellendi.
- Salım/afterglow çizimine üç farklı düzlemde dönen, oda yarıçapına clamp edilen 3B pressure-crown halkaları eklendi.
- Mevcut şok dalgaları, çatlaklar, enerji kolonları ve artçı efektler korunur.
- `AtomicManager` değiştirilmedi. 10 saniyelik hasar bölümü ve 20 darbe / 0,5 saniye davranışı mevcut taban kodundaki gibi kalır.

## 4. Unlimited Blade Works

- Saldırı/çarpışma/hasar yöneticisi değiştirilmedi.
- Yalnızca altın kılıç portalının görseli geliştirildi: arka, orta ve ön açıklık düzlemleri, karşı yönlerde dönen halkalar, derinlik hissi, 28 adımlı iç spiral, segmentli glyph yayları ve 12 radyal rune işareti.
- Mevcut 42 dekoratif kılıç, 25 saldırı kılıcı ve 1850 temel hasar dağılımı korunmuştur.

## Değişen dosyalar

### Java (4)
- `client/MuichiroPlushRenderer.java`
- `client/HollowPurpleSixStageRenderer.java`
- `client/AtomicRenderer.java`
- `client/UnlimitedBladeWorksRenderer.java`

### Shader (2)
- `shaders/core/hollow_purple.fsh`
- `shaders/core/atomic_energy.fsh`

### Plush textures (7)
- `muichiro_plush_face_open.png`
- `muichiro_plush_face_blink.png`
- `muichiro_plush_face_smile.png`
- `muichiro_plush_fleece.png`
- `muichiro_plush_hair.png` (yeni)
- `muichiro_plush_skin.png` (yeni)
- `muichiro_plush_uniform.png` (yeni)

Toplam 13 kaynak/varlık dosyası değişti veya eklendi. Başka kaynak dosyası silinmedi.

## Korunan kritik dosyalar

Aşağıdakiler taban ZIP ile SHA-256 karşılaştırmasında birebir eşleşti:

- `ultimate/UnlimitedBladeWorksManager.java`
- `ultimate/HollowPurpleManager.java`
- `ultimate/AtomicManager.java`
- `registry/MiniChaosConfig.java`
- `registry/MiniChaosClientConfig.java`
- `network/ModNetwork.java`
- `client/UnlimitedBladeWorksCinematicCamera.java`

## Otomatik kontroller

- Kaynak ZIP yapısı oluşturuldu ve `unzip -t` ile bütünlük kontrolü yapılmalıdır.
- 10 JSON dosyası Python JSON parser ile doğrulanmıştır.
- 13 PNG dosyası Pillow ile açılıp `verify()` kontrolünden geçirilmiştir.
- 7 Muichiro doku yolunun Java renderer içinde karşılığı ve resource dosyası bulunur.
- Hollow Purple ve Atomic shader JSON/VSH/FSH dosyalarının varlığı ve uniform isimleri statik olarak karşılaştırılmıştır (`ModelViewMat`, `ProjMat`, `Time`, `CameraPos`).
- `javac --release 17 -proc:none` kaynak taraması yapılmıştır. Ortamda Forge/Minecraft bağımlılıkları bulunmadığından 2431 unresolved package/symbol tanısı döner; filtrelenen Java sözdizimi tanısı 0'dır. Bu başarılı derleme değildir.
- `gradle`, `gradlew`, Java 17 ve `glslangValidator`/`glslc` mevcut değildir. Bu nedenle Forge derlemesi, JAR üretimi ve GPU shader derlemesi yapılamamıştır.

## Bilinen sınırlar / kullanıcı oyun testinde kontrol etmeli

1. Peluşun dünya, 1P/3P el ve GUI görünümünde gerçek konumu/ölçeği; yüzün ön tarafa oturması; saçların yüzü kapatmaması.
2. F3+B kapalıyken seçim kutusunun karakterle uyumu.
3. Hollow Purple altı aşamasının süreleri, küre şeklinin uçuş boyunca korunması, shader derlenmesi ve duvar/hasar senkronizasyonu.
4. Atomic pressure-crown halkalarının patlama kompozisyonu ve oda sınırında kalması.
5. UBW portal halkalarının görünürlüğü, kaynak kılıçla hizası ve mevcut saldırı davranışında regresyon olmaması.

**Derleme/oyun testi yapılmış gibi sunulmaz.** JAR bu pakete eklenmemiştir.
