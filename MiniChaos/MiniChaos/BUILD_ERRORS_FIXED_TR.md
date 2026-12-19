# Mini Chaos — Derleme Hata Düzeltmeleri

Bu yama, paylaşılan GitHub Actions `compileJava` logundaki hatalara göre hazırlanmıştır.

## Bu sürümde yapılan düzeltmeler

- `AtomicManager`: Forge config `DoubleValue.get()` sonucu `floatValue()` ile açıkça dönüştürülür.
- `GateOfBabylonManager`: salvo hasar değeri `floatValue()` ile açıkça dönüştürülür.
- `HollowPurpleManager`: `BlockPos` sıralamasında türü açıkça belirtilmiş lambda kullanılır; comparator tür çıkarımı hatası giderilir.
- `ChaosOrbRenderer`: `drawSwordPrism` çağrısından desteklenmeyen fazladan renk/alpha parametresi çıkarılır.
- İstenmeyen eski sistemlerin kaynak sınıfları bu projede bulunmaz: Eclipse Howl, Meteor Rain, eski dragon ultimate / `UltimateManager`, DragonMesh ve `CHAOS_SCORCHED_STONE`.
- `ModSounds` yalnızca üç aktif yeteneğin ses olaylarını kaydeder. Eski Eclipse/meteor/dragon ses referansları yoktur.

## Çok önemli GitHub notu

Paylaşılan hata günlüğündeki derleme yolu `MiniChaos/src/main/java/...` idi. Önceki kaynakları ZIP'in üzerine kopyalamak, silinmiş Java dosyalarını klasörde bırakabilir. Bu yüzden mevcut `MiniChaos` klasörünü GitHub deposundan tamamen silin ve bu ZIP'teki yeni `MiniChaos` klasörünü aynı yere yükleyin. Dosyaları eski klasörün üzerine birleştirmeyin.

Yeni GitHub Actions iş akışı hem `MiniChaos/` alt klasöründeki projeyi hem de kök dizindeki projeyi bulur; eski yetenek kaynakları kalmışsa derlemeden önce açık hata verir.

## Test sınırı

JSON ve kaynak tutarlılığı kontrolleri yapıldı. Gate Projectile Layout yardımcı sınıfı ayrıca saf Java testiyle kontrol edildi. Bu çalışma ortamında ağ erişimi olmadığı ve Gradle 8.8 dağıtımı bulunmadığı için ForgeGradle derlemesi çalıştırılamadı. Bu nedenle GitHub Actions sonucunun başarılı olduğu iddia edilmemektedir.
