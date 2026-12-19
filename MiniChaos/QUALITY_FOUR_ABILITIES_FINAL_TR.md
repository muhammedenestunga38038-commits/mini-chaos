> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

> **TARİHSEL RAPOR:** Bu belge önceki bir revizyona aittir. Güncel değerler için `QUALITY_TARGET_9_REVISION_REPORT_TR.md` dosyasına bakın. Gate of Babylon artık 32 portaldır; Cosmic Atomic arazi yıkım yarıçapı artık 100 bloktur.

# Mini Chaos — Dört Özellik Kalite Revizyonu

Hedef proje: **Mini Chaos** — Minecraft Forge 1.20.1, Java 17, Mod ID `mini_chaos`.

Bu çalışma yalnızca mevcut Mini Chaos kaynak ağacı üzerinde yapıldı. Başka mod veya proje kaynakları eklenmedi.

## 1. Muyi Peluş

- Yuvarlatılmış, yüksek bölümlü elipsoid yüzeyler ve eğri tüp saç geometrileri korundu ve genişletildi.
- Arka saç kütlesini bölmek için ayrı kavisli saç tutamları, önde ayrı kakül tutamları, yan saç katmanları ve turkuaz uç geçişleri eklendi.
- Yüz, 256×256 RGBA ifadelerle kavisli kafa yüzeyine sarılıyor: açık göz, kırpma, gülümseme ve kırpma+gülümseme.
- Kıyafet dikişleri, yaka/lapel detayları, göğüs süsleri, fiyonk ve ayrı el/parmak biçimleri artırıldı.
- Yüz dokusu vertex tint değeri düzeltilerek 0–1 aralığına getirildi; aksi hâlde parlaklık/renk hesaplaması hatalı olabilirdi.
- Göz kırpma, gülümseme, hafif kafa/gövde salınımı ve saç hareketi korunuyor.
- Blok şekli ve render bounding box modeli çevreleyecek biçimde tanımlı; görünmez kafes entity eklenmedi.

## 2. Gate of Babylon

- 32 portal, 4 dalga × 8 silah düzeni korunuyor; tüm portal kimlikleri her kullanımda benzersiz.
- Portal konumları, yükseklikleri, derinlikleri, boyutları ve yönleri birbirinden farklı.
- Silah çıkışının ilk bölümü kendi portal normalini takip ediyor; ardından saldırı vektörüne yumuşak biçimde yöneliyor.
- Dikey yörünge artık dünya Y ekseni yerine oyuncunun atışına ait yerel up eksenini kullanıyor; yukarı/aşağı bakışta görsel ve çarpışma yolu eşleşiyor.
- Kılıç, mızrak, ok ve boyutsal mızrak için ayrı şekiller; hacimli şaftlar, fasetli başlıklar, mücevher parçaları ve uçuş izleri bulunuyor.
- Sunucunun doğruladığı isabet noktası, istemcilere ayrı darbe efekti paketiyle iletiliyor.
- Gate zaman paketi kodlayıcı/çözücü alan sayısı eşitlendi. Önceki arşivdeki fazladan `readFloat()` alanı kaldırıldı.
- Tekrarlanmış `rod`, `drawGem` ve portal faz yardımcı metotları kaldırıldı.

## 3. Hollow Purple

- Mavi ve kırmızı kaynak enerjileri ayrı görünmeye devam ediyor; shader renk karışımı bu kaynak renkleri koruyacak şekilde ayarlandı.
- Yakınsama, mor-beyaz merkez, ilerleyen ışın, örgülü enerji lifleri, bükülmüş dış kılıflar ve çarpışma halkaları ayrı katmanlarda.
- Yeni `hollow_purple` GLSL shader'ı dört oktavlı akışkan gürültü, domain warp, enerji damarları ve yüzey kenarı aydınlatması kullanıyor.
- Işın kesiti hasar/yıkım koridoruyla daha iyi eşleşecek ölçüde genişletildi.
- Çarpışma çekirdeği ve üç boyutlu şok halkaları genişletildi.
- Blok yıkımında merkez garanti yoğun, dış kenar olasılıksal olarak daha seyrek olacak biçimde radyal düşüş artırıldı.
- Yıkım sistemi sunucu tarafında kalıyor; hedef başına tek vuruş davranışı ve varsayılan 2500 hasar korunuyor.
- Önemli görsel sınırlama: Shader ve geometri dünya-uzayında hacim/ışık bozulması üretir. Kamera framebuffer'ını örnekleyen tam ekran post-process refraction uygulanmış değildir.

## 4. Cosmic Atomic

- Mevcut animasyon akışı, renk paleti, sesler, 6500 varsayılan hasar ve görsel katmanlar korunuyor.
- Atomic shader'ının domain-warped plazma görünümü korunuyor.
- Önceki en yakın-iki oyuncu sınırı ve kalite ayarına bağlı efekt düşürme davranışı kaldırıldı; kapsamdaki tüm aktif efektler aynı detayda çiziliyor.
- Arazi yarıçapı yatayda **338 blok**. Bu dairesel alanın tam ızgara hesabı **358.805 X/Z sütunu**; kaynak kodu hesaplanan sayıyı doğruluyor.
- Krater derinliği merkezde en çok 46 blok ve kenara doğru kademeli azalıyor.
- Entity etki yarıçapı ayrı bir ayar olarak 48 blok; arazi yarıçapıyla karıştırılmamalı.
- Yalnızca sunucuda zaten yüklenmiş chunk'lar işlenir. Sistem 338 blok yarıçaplı alanı zorla chunk-load etmez; yüklenmemiş alanlarda bloklar, chunk sonradan yüklenirse değil, bu iş sırasında o sütun atlandığı için o kullanımda değişmeden kalabilir.

## Doğrulamalar

Kaynak/hesap kontrolleri:

- 32 farklı portal kimliği ve her dalgada dört silah türü: geçti.
- Portal konum/yükseklik/derinlik fonksiyonları: sabit değil, çeşitlilik var.
- Gate paketindeki encode/decode alan sayısı: eşleşiyor.
- Hollow Purple ve Atomic shader JSON/resource dosyaları: mevcut ve JSON geçerli.
- 338 blokluk daire sütun sayısı: 358.805 ile eşleşiyor.
- Cosmic Atomic: 338 terrain radius, 48 entity radius, 6500 varsayılan hasar doğrulandı.
- Değiştirilen Java kaynaklarında tekrar eden metot imzaları ve temel ayraç dengesi kontrol edildi.
- Java kaynakları `javac` ile sözdizimi taramasından geçirildi; Forge/Minecraft bağımlılıkları ortamda olmadığı için gerçek derleme yapılamadı.

**Yapılmayan testler:** Gradle/Forge derlemesi ve gerçek Minecraft oyun içi testleri. Bu nedenle bu rapor derleme veya oyun içi başarı iddiası değildir. Özellikle shader'ın GPU üzerinde yüklenmesi, modelin oyundaki gerçek görünüşü ve geniş arazi yıkımının sunucu davranışı oyunda doğrulanmalıdır.
