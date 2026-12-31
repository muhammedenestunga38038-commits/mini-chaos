> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

> **TARİHSEL RAPOR:** Bu belge önceki bir revizyona aittir. Güncel değerler için `QUALITY_TARGET_9_REVISION_REPORT_TR.md` dosyasına bakın. Gate of Babylon artık 32 portaldır; Cosmic Atomic arazi yıkım yarıçapı artık 100 bloktur.

# Mini Chaos — Üç Özelliğin Kalite ve Model Revizyonu

Hedef: Minecraft Forge 1.20.1 / Java 17 / Mod ID `mini_chaos`.

## 1. Muyi Peluş
- Yüz atlası yeniden çizildi: 256×256 RGBA, yüksek çözünürlüklü turkuaz gözler, katmanlı iris/parlaklık, yumuşak pembe yanaklar ve ayrı göz kırpma/gülümseme kareleri.
- Eğri yüzey kaplamasının ağ çözünürlüğü 28×22'den 48×40'a çıkarıldı; yüz dokusu başın oval yüzeyini daha sık örnekliyor.
- Uzun saç kütlesine ek ayrı hacimli saç tutamları ve daha yüksek çözünürlüklü turkuaz uç vurguları eklendi.
- Göz kırpma/gülümseme zamanlaması daha seyrek ve iki kısa doğal ifadeye göre düzenlendi.
- Blok çarpışma şekli tek büyük kutu yerine oturma alanı, gövde ve kafa/saç hacmini yaklaşık izleyen birleşik şekle dönüştürüldü.

## 2. Gate of Babylon
- Portal sayısı 32 olarak ayarlandı: 8 sütun × 4 sıra.
- Saldırı 4 dalgaya ayrıldı; her dalgada 8 farklı portal 8 silah çıkarıyor. Toplam 32 portalın her biri bir kez kullanılıyor.
- Dağılım daha geniş, farklı yükseklik/derinliklerde ve portal yönleri birbirinden farklı olacak şekilde güncellendi.
- Portal açılma gecikmeleri, boyutları ve altın formasyon çizgileri yeni yoğunluğa uyarlandı.
- Sunucu çarpışması ve istemci uçuşu aynı ortak portal/silah yörünge fonksiyonlarını kullanmaya devam ediyor.
- Dört silah görsel sınıfı ve mevcut koordineli dalga/çarpışma sistemi korundu.

## 3. Hollow Purple
- Mavi/kırmızı birleşme, ayrı enerji kaynakları ve mevcut 35 saniyelik sinematik akış korundu.
- Mor-beyaz merkez daha fazla katman ve daha yoğun iç çekirdekle yeniden dengelendi.
- Işın çevresine kırık uzamsal bükülme yayları eklendi; düz bir halka veya vanilla parçacık sistemi kullanılmıyor.
- Işın genişliği 8.5'ten 10.5 bloğa, yüksekliği 6.5'ten 8 bloğa çıkarıldı.
- Gerçek blok kaldırma koridoru aynı ölçülerle genişletildi; batch başına sunucu işi kontrollü tutuldu.
- Hedef başına tek vuruş davranışı ve mevcut hasar ayarı değişmedi.

## Test durumu
- Kaynak metin kontrolleri: 32 portal / 4×8 dalga / 32 benzersiz portal indeksi doğrulandı.
- Hollow Purple arazi ofseti: yaklaşık 17,755 blok; 40,000 üst sınırının altında.
- Yüz atlası: dört varyantın her biri 256×256 RGBA olarak üretildi.
- Gradle derlemesi: bu çalışma ortamında Gradle ve proje wrapper'ı bulunmadığından çalıştırılamadı.
- Minecraft oyun içi test: yapılmadı. Bu nedenle modelin son görünüşü, animasyon akıcılığı ve çok oyunculu senkronizasyon henüz oyun içinde onaylanmış değildir.

## Kapsam
Yalnızca mevcut Mini Chaos projesi düzenlendi. Mod ID, Forge/Minecraft sürümü, kayıt sistemi, Chaos Orb ve diğer özelliklerin kayıtları değiştirilmedi. Önceki pakette bulunan Cosmic Atomic 338 blok arazi yarıçapı değişikliği korunmuştur; bu revizyonun parçası olarak yeniden düzenlenmemiştir.
