# Mini Chaos V7 — Derleme Hatası Düzeltme Raporu

## Tespit edilen kök neden

`src/main/java/com/example/minichaos/client/vfx/VfxPipeline.java` içindeki `HdrTarget`, Minecraft 1.20.1 / Forge 47.2.0 tarafındaki `com.mojang.blaze3d.pipeline.RenderTarget.createBuffers(int, int, boolean)` metodunu `@Override` etmeye çalışıyordu.

Bu metod `RenderTarget` sınıfında package-private erişime sahip. Modun `com.example.minichaos...` paketi, Minecraft'ın `com.mojang.blaze3d.pipeline` paketinden farklı olduğu için bu metot mod sınıfından override edilemez. Bu nedenle Java derlemesi başarısız olur.

## Uygulanan düzeltme

- `HdrTarget.createBuffers(...)` override metodu kaldırıldı.
- HDR renk dokusu, `TextureTarget` kurucusu framebuffer ve renk dokusunu oluşturduktan hemen sonra RGBA16F olarak yeniden tahsis ediliyor.
- Önceden bağlı olan OpenGL 2D texture ID'si işlem öncesinde kaydedilip işlem sonunda geri yükleniyor.
- Linear texture filtering korunuyor.
- HDR render target tasarımı ve VFX pipeline akışı korunuyor.

## Değiştirilen dosya

- `src/main/java/com/example/minichaos/client/vfx/VfxPipeline.java`

## Değiştirilmeyen sistemler

Cosmic Atomic, Hollow Purple, Unlimited Blade Works, sinematik zaman çizelgeleri, ağ paketleri, hasar değerleri, yetenek süreleri ve Muyi peluş model/dokuları değiştirilmedi.

## Doğrulama durumu

- Java kaynakları üzerinde bağımlılıksız sözdizimi taraması yapıldı; Minecraft/Forge sınıfları mevcut olmadığından tam tip denetimi yapılamadı.
- Forge 1.20.1 / 47.2.0 `RenderTarget` API dokümantasyonundaki `createBuffers` erişim düzeyi kontrol edildi.
- Gradle `clean build` bu çalışma ortamında çalıştırılamadı; ortamda Gradle/Gradle Wrapper ve ForgeGradle bağımlılık önbelleği yok, ayrıca dağıtım sunucularına ağ erişimi bulunmuyor.

Bu nedenle düzeltme, tespit edilen Java erişim/override hatasını giderir; fakat yeni GitHub Actions çalışması başarılı olmadan tüm V7 derlemesinin geçtiği iddia edilmez.
