# Mini Chaos V7 — GitHub Actions Derleme Düzeltmesi

## CI hatasının gerçek nedeni

Kullanıcının paylaştığı GitHub Actions çıktısında `:compileJava` aşamasında toplam 6 adet `cannot find symbol` hatası var. Hataların tamamı şu üç eski kaynak dosyadaki `fx.stageAgeTicks()` çağrılarından geliyor:

- `HollowPurpleSixStageRenderer.java` (1 çağrı)
- `HollowPurpleRenderer.java` (1 çağrı)
- `HollowPurpleCinematicCamera.java` (4 çağrı)

V7 ZIP'inin kendi kaynak ağacında bu üç dosya bulunmuyor. V7, Hollow Purple görüntüsünü ortak `VfxPipeline` / `VfxLayers` hattına; kamera ve sinematik yönetimini de yeni cinematic sistemine taşımış. Sorun, V7 ZIP'i mevcut GitHub checkout klasörünün üzerine çıkarıldığında önceki sürümden kalan bu eski `.java` dosyalarının derlemeye dahil edilmesi.

## Uygulanan düzeltme

- `build.gradle` içindeki mevcut `removeObsoleteGateOfBabylonSources` temizleme görevine üç eski Hollow Purple sınıfı için tam dosya adı filtreleri eklendi.
- Görev zaten `compileJava` öncesinde çalıştığı için, var olan checkout üzerinde kalmış bu dosyalar derlemeden önce silinecek.
- Eski renderer/camera sınıflarını V7'ye taşımadım ve onlara yapay `stageAgeTicks()` metodu eklemedim. Bu, V7'nin yeni VFX hattıyla çift çizim ve kamera çakışması riskini önler.
- Önceki ara düzeltmede değiştirilmiş `VfxPipeline.java`, orijinal V7 ZIP'indeki sürüme geri alındı. Paylaşılan CI logunda bu dosyaya ait derleme hatası yoktu; dolayısıyla gerçek sorunu çözmek için gereksiz HDR kod değişikliği bırakılmadı.

## Korunan alanlar

Cosmic Atomic, Hollow Purple V7 VFX zaman çizelgesi, Unlimited Blade Works, hasar değerleri, yetenek süreleri, ağ paketleri, Muyi modeli/dokuları ve shader kaynakları değiştirilmedi. `VfxPipeline.java` orijinal V7 içeriğiyle birebir geri yüklendi.

## Doğrulama durumu

- CI logundaki altı hatanın kaynak dosyaları ve çağrıları doğrulandı.
- V7 ZIP'inde üç eski sınıfın bulunmadığı doğrulandı.
- Gradle temizleme görevinin `compileJava` öncesinde çalıştığı doğrulandı.
- Bu ortamda `gradle` ve Gradle Wrapper bulunmadığından `gradle clean build` çalıştırılamadı. Bu nedenle yeni GitHub Actions koşusu başarılı olmadan derlemenin geçtiği iddia edilmez.
