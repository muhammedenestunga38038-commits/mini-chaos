> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

> **TARİHSEL RAPOR:** Bu belge önceki bir revizyona aittir. Güncel değerler için `QUALITY_TARGET_9_REVISION_REPORT_TR.md` dosyasına bakın. Gate of Babylon artık 32 portaldır; Cosmic Atomic arazi yıkım yarıçapı artık 100 bloktur.

# Mini Chaos – Yüksek Görsel Kalite Güncellemesi

## Gate of Babylon
- 150 ayrı altın boyut kapısı, 15 sütun x 10 sıra kemerli 3D düzen.
- Beş dalgada her biri farklı 30 kapıdan çıkan toplam 150 kraliyet kılıcı.
- Kılıçlar eğrisel/yaylı uçuş yolu, yön teğeti, kendi ekseninde dönüş ve altın izlerle hareket eder.
- İstemci çizimi ve sunucu çarpışma kontrolü aynı dünya-koordinatı yol fonksiyonunu kullanır.
- Portal mesh ayrıntısı düşük/orta/yüksek VFX ayarına göre ölçeklenir; varsayılan yüksek kalite.
- Sinematik kamera 150 kapının tamamını çerçeveleyecek şekilde genişletildi.
- Hasar ayarı 4538 toplam değerini beş dalgaya böler.

## Hollow Purple
- Blue ve Red birleşim efektleri korunur; birleşimden sonra tek mor-beyaz enerji huzmesi oluşur.
- Huzme her uygun LivingEntity hedefine büyü başına yalnızca bir kez 2500 hasar uygular; zamanla tekrar hasar vermez.
- Takım/ittifak ve sunucu PvP kuralları korunur.
- Özgün sentezlenmiş Blue, Red ve birleşme sesleri eklenmiştir.

## Muyi Plush
- Oturan chibi model %1.65 blok birimi ölçeğine çıkarıldı.
- Gerçek yüz sprite katmanı saç perçemlerinin önüne taşındı; göz kırpma ve gülümseme kareleri açıkça seçilir.
- Çiçek tokaları yüz katmanının önünde kalacak şekilde derinlikleri ayarlandı.
- Uzatılmış render bounding box, büyük modelin kamera tarafından erken kesilmesini önler.

## Korunanlar
- Cosmic Atomic dosyaları ve 6500 hasar ayarı değiştirilmedi.
- Chaos Orb, üç yeteneğin kayıt/seçim sistemi ve mevcut Muichiro Plush blok kaydı korundu.
- Önceden kaldırılmış iki crafting tarifi geri eklenmedi.
- Gate ve Hollow sesleri özgün sentezlenmiş OGG dosyalarıdır; anime ses kayıtları kopyalanmamıştır.

## Doğrulama
Kaynak ve JSON statik kontrolleri yapılmalıdır. ForgeGradle derlemesi, bu çalışma ortamında Gradle/Forge bağımlılıkları bulunmadığından ayrıca GitHub Actions üzerinde doğrulanmalıdır.
