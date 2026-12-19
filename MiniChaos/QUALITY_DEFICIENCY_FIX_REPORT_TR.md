> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

# Mini Chaos — Kalite Eksikleri Düzeltme Raporu

Hedef: Minecraft Forge 1.20.1, Java 17, mod kimliği `mini_chaos`.

Bu revizyon yalnızca mevcut Mini Chaos projesindeki Muyi Peluş, Gate of Babylon ve Hollow Purple dosyalarını değiştirmiştir. Diğer yetenekler, Chaos Orb kayıtları ve tarifler bu çalışma kapsamında değiştirilmemiştir.

## 1. Muyi Peluş

- Yüz dokusunu kafa küresinin önüne düz bir kart gibi yerleştirmek yerine 96 × 64 bölümlü kavisli yüzey ağına sardım.
- Göz, iris, göz bebeği ve parlaklık katmanlarını ayrı geometri parçaları olarak korudum; göz kırpma ve gülümseme geçişlerini animasyon iskeletine bağladım.
- Saçları yalnızca büyük kütlelerden oluşmayacak şekilde 9 ön perçem, 8 yan/arka tutam ve 7 tepe lifi ile ayrı Bezier tüp ağlarına böldüm. Uçlarda lacivertten turkuaza renk geçişi var.
- Baş, kulak, saç, kıyafet, fiyonk, düğme, arma, kol ve eller için hacimli elipsoid/ağ parçaları ve kumaş dikiş ayrıntıları eklendi.
- Blok seçim/çarpışma şekli büyük tam-küp hacim yerine peluşun oturan siluetine yakın parçalara ayrıldı.
- Nefes, baş salınımı, kol ve saç uçlarında küçük bekleme hareketleri korunup yumuşatıldı.

## 2. Gate of Babylon

- 32 portalın tamamı korunuyor: 4 dalga × 8 silah. Her portal kimliği tam bir kez kullanılır.
- Dört ayrı silah sınıfı (kılıç, mızrak, ok ve boyutsal mızrak) her dalgada bulunur.
- Portal ağızları derinlikli diskler, birden fazla altın halka, iç spiral, dişler, rünler ve ince enerji çizgileriyle çizilir.
- Silahlar portal merkezinin gerisinden başlar, ilk bölümde o portala ait normal yönünde dışarı çıkar ve daha sonra hedef saldırı hattına yumuşak biçimde döner.
- Sunucu çarpışması ve istemci görsel uçuşu aynı `GateProjectileLayout` matematiğini kullanır.
- Sunucunun doğruladığı isabet konumu ve silah türü yeni `GateImpactFxPacket` ile yakındaki istemcilere gider; çarpışmada halka, ışın ve parça efektleri görünür.
- Yakındaki birden fazla Gate kullanıcısı arasından yalnızca en yakın ikisini seçen sınır kaldırıldı. VFX kalite kademesi bu çiziciden kaldırıldı; isabet efektleri için 256 öğelik görsel kuyruk sınırı da kaldırıldı.

## 3. Hollow Purple

- Mavi ve kırmızı kaynaklar ayrı katmanlar, spiral plazma şeritleri ve birleşme bağlarıyla yaklaşır; birleşme sırasında mor-beyaz merkez katmanlı şekilde belirir.
- Tekil bir küre yerine kesişen 3D torus kabukları, elektrik yayları, içe çekilen parçalar ve yoğun merkez kullanılır.
- Işın dört hacimli tüp katmanından, 96 bölümlü yan izlerden, sekiz örgülü filamentten, 16 kırık uzamsal şerit bandından ve yan elektrik yaylarından oluşur.
- Çarpışmada birden fazla hacimli şok kabuğu, kesişen halkalar ve parçalanma çizgileri görünür.
- Görsel ışın, sunucu hasar koridoru ve arazi yıkımı artık oyuncunun hem yaw hem pitch bakış açısını izler. `HollowPurpleFxPacket` bu nedenle pitch bilgisini de senkronize eder; ağ protokol sürümü 10'a çıkarıldı.
- Yıkım ofsetleri 28.611 benzersiz blok konumu üretir; merkez yoğun, dış kenarlar düzensiz seyreltilmiş şekilde işlenir. İşleme partisi 900 blok/tick, üst sınır 65.000 olarak kalır. Mevcut hasar yapılandırması ve hedef başına tek vuruş davranışı değiştirilmemiştir.
- Hollow Purple çizicisinden VFX kalite kademesi ve en yakın iki efekt sınırı kaldırıldı.

## Doğrulama

- Gate hesaplayıcısı, bağımsız bir `Vec3` test uyarlamasıyla derlendi ve çalıştırıldı: 32 benzersiz portal, dört silah türü, 32 sonlu uçuş yolu, hedef düzleminde `Y = 0.95` ve ardışık tick başına en fazla 1.72 blok konum farkı doğrulandı.
- Hollow Purple arazi ofseti sayımı 28.611 benzersiz konum verdi; 65.000 sınırının altında.
- Hollow Purple paket kodu, sunucu gönderimi ve istemci alımı yaw + pitch alanları bakımından eşleştirildi.
- Muyi Peluş tarafından başvurulan dört doku dosyasının tümü projede mevcut.
- Tüm Java kaynakları `javac` ayrıştırıcısından geçirildi; sözdizimi/ayrıştırma hatası raporlanmadı. Ancak Minecraft/Forge bağımlılıkları bu ortamda bulunmadığından `javac` tam derleme yapamadı.

## Test kısıtı

Bu çalışma ortamında `gradlew` betiği ve sistem Gradle kurulumu yoktur. Bu nedenle Forge Gradle derlemesi ve gerçek Minecraft oyun içi görsel/işlev testi yapılamadı. Bu rapor, kaynak ve bağımsız matematik testlerinin sonuçlarını verir; oyun içinde doğrulanmış kalite veya başarılı JAR derlemesi iddiasında bulunmaz.
