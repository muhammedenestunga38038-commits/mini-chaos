> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

# Derleme Hataları Düzeltmesi

Bu güncelleme, GitHub Actions çıktısında bildirilen beş Java derleme hatasını hedefler.

## 1. GateOfBabylonRenderer.java

- `drawVolley` içindeki `segment(...)` çağrısına karşılık gelen yardımcı metot sınıfa eklendi.
- Metot, iki `Vec3` noktası arasında renkli, kamera/dünya uzayında bir şerit geometrisi üretir ve sıfıra yakın uzunluklu segmentlerde güvenli biçimde çıkar.
- Çağrının parametre imzası birebir eşleşir: `BufferBuilder, Matrix4f, Vec3, Vec3, double, float, float, float, float`.

## 2. MuichiroPlushRenderer.java

- Forge/Minecraft 1.20.1 `VertexConsumer.normal(...)` çağrısına `PoseStack.Pose` yerine normal matrisi verildi.
- Dört yüz köşesinin tamamında `pose.normal()` kullanılıyor.

## Doğrulama durumu

- Düzenlenen kaynak satırları ve ZIP bütünlüğü yerel olarak kontrol edildi.
- Bu çalışma ortamında Gradle 8.8 ve ForgeGradle bağımlılık önbelleği bulunmadığından tam `gradle clean build --no-daemon` çalıştırılamadı.
- Bu nedenle GitHub Actions sonucu beklenmelidir; burada başarılı derleme iddiası yapılmamaktadır.
