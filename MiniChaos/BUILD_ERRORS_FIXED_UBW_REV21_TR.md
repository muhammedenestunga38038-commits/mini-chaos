# Mini Chaos — Unlimited Blade Works Rev. 2.1 Derleme Düzeltmeleri

Bu revizyonda GitHub Actions çıktısındaki iki kök neden ele alındı:

1. `UnlimitedBladeWorksRenderer.java` içindeki `Heightmap` import'u Minecraft 1.20.1'in doğru paketi olan `net.minecraft.world.level.levelgen.Heightmap` olarak düzeltildi. Kullanım noktaları aynı bırakıldı.
2. `GateOfBabylonManager.java`, yeni ZIP mevcut klasörün üzerine çıkarıldığında eski kaynak ağacında kalabiliyordu. `compileJava` öncesine `removeObsoleteGateOfBabylonSources` görevi eklendi. Bu görev eski `*Babylon*.java` kaynaklarını ve eski Babylon ses dosyalarını kaldırır. Böylece eski manager'ın silinmiş `BABYLON_*` seslerine ve `GATE_VOLLEY_DAMAGE` ayarına yaptığı referanslar derlemeye girmez.

## Kontrol durumu

- Aktif `src/main/java` ağacında Gate of Babylon Java kaynağı bulunmuyor.
- Aktif kaynaklarda `BABYLON_*`, `GATE_VOLLEY_DAMAGE` ve `4538` referansları bulunmuyor.
- `Heightmap` import'u ve üç kullanım noktası kontrol edildi.
- ZIP bütünlük testi çalıştırıldı.
- Bu çalışma ortamında Gradle/Gradle Wrapper ve ForgeGradle bağımlılık cache'i bulunmadığından tam `gradle clean build` çalıştırılamadı. Bu nedenle derlemenin başarılı olduğu iddia edilmiyor.

## GitHub'a aktarma

En güvenli yöntem eski `MiniChaos` klasörünü repodan tamamen silmek, değişikliği commit etmek, ardından bu ZIP'teki `MiniChaos` klasörünü temiz olarak yüklemektir. Bu revizyondaki Gradle temizleme görevi eski Babylon Java kaynaklarını üstüne yazma durumunda da derlemeden önce kaldırır.
