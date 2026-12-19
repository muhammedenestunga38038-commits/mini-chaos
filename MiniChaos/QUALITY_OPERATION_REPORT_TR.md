> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

> **TARİHSEL RAPOR:** Bu belge önceki bir revizyona aittir. Güncel değerler için `QUALITY_TARGET_9_REVISION_REPORT_TR.md` dosyasına bakın. Gate of Babylon artık 32 portaldır; Cosmic Atomic arazi yıkım yarıçapı artık 100 bloktur.

# MINI CHAOS — KALİTE VE DÜZELTME OPERASYONU

**Durum:** Kaynak kodu güncellemesi hazırlandı; gerçek Minecraft oyun testi ve Gradle derlemesi bekliyor.  
**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`  
**Temel alınan arşiv:** `MiniChaos_Pro_Cinematic_Refinement_CompileFix2.zip`

Bu güncelleme yalnızca mevcut Mini Chaos projesine aittir. Dimensional Nexus'tan hiçbir kod, dosya veya özellik alınmamıştır.

## 1. Muyi Plush

### Değiştirilen dosyalar
- `src/main/java/com/example/minichaos/client/MuichiroPlushRenderer.java`
- `src/main/java/com/example/minichaos/block/MuichiroPlushBlock.java`
- `src/main/resources/assets/mini_chaos/textures/entity/muichiro_plush_white.png`

### Yapılanlar
- Görünür model; küp parçaları yerine yumuşak ışık normallerine sahip, UV eşlemeli elipsoit ağlardan çizilecek şekilde yenilendi.
- Baş, gövde, oturan bacaklar, ayaklar, kollar, birleşen eller ve aksesuarlar ayrı hacimli geometri olarak oluşturuldu.
- Yüz dokusu düz bir billboard yerine başın elipsoit yüzeyine kavisli olarak sarılıyor.
- Üniforma ayrıntısı da gövde yüzeyine kavisli eşlendi.
- Saçlar arka hacim, taç, ayrı perçem tutamları ve iki uzun yan tutam olarak ayrıldı. Yan tutamlara lacivertten turkuaza geçiş sağlayan üst üste renk bantları eklendi.
- Turkuaz çiçek tokaları ayrı 3D petal geometrileri olarak çiziliyor.
- Beyaz taban dokusuna hafif lif/nal yüzeyi eklendi; renklendirme sistemi aynı dokuyu materyal olarak kullanıyor.
- Mevcut göz kırpma ve gülümseme kareleri korunarak kullanılıyor. Kafa, gövde, kollar ve saç tutamlarında hafif idle hareketleri sürdürülüyor.
- Blok seçme/çarpışma şekli, modelin yaklaşık 1.5 blok genişliğine ve 2.12 blok yüksekliğine yaklaşacak şekilde genişletildi.

### Test durumu
Modelin gerçek oyun içi görünüşü, yüzün yan açılardaki oturması ve çarpışma sınırı henüz Minecraft içinde doğrulanmadı. Bu nedenle nihai model kabulü verilmiş değildir.

## 2. Gate of Babylon

### Değiştirilen dosyalar
- `src/main/java/com/example/minichaos/ability/GateProjectileLayout.java`
- `src/main/java/com/example/minichaos/client/GateOfBabylonRenderer.java`

### Yapılanlar
- 150 portalın tamamı korunuyor; konumları daha geniş yükseklik ve derinlik dağılımına sahip 3D fan düzenine taşındı.
- Her portal için ayrı normal/yön vektörü, sağ vektörü ve üst vektörü hesaplanıyor.
- Silahın ilk konumu kendi portalının arka yüzeyinden başlıyor; ilk çıkış hareketi portal normaline göre, devamındaki kavisli yol saldırı yönüne göre hesaplanıyor.
- Aynı `GateProjectileLayout` fonksiyonları hem istemci çiziminde hem sunucu çarpışma kontrolünde kullanılıyor. Böylece görsel yol ile çarpışma yolu ortak matematiğe dayanıyor.
- Silah türü artık sabit değil. Kılıç, mızrak, ok benzeri cıvata ve boyutsal mızrak olmak üzere dört görsel sınıf deterministik biçimde dağıtılıyor.
- Silah uzunluğu ve çarpışma yarı genişliği de türe göre değişiyor.
- 5 dalga × 30 silah = 150 benzersiz portal eşleşmesi korunuyor.

### Kaynak düzeyinde kontrol
Bağımsız Java testinde 150 portal kimliğinin tamamının tekil olduğu, dört silah türünün de dağılımda bulunduğu, portal normallerinin normalize olduğu ve tüm uçuş örneklerinin sonlu koordinatlar ürettiği doğrulandı.

### Test durumu
Minecraft istemcisinde 150 portalın birlikte görünüşü, silahların portal yüzeyini geçişi, mob çarpışmaları ve hasar henüz test edilmedi.

## 3. Hollow Purple

### Değiştirilen dosyalar
- `src/main/java/com/example/minichaos/ultimate/HollowPurpleManager.java`
- `src/main/java/com/example/minichaos/client/HollowPurpleRenderer.java`

### Yapılanlar
- Işın uzunluğu 60 bloktan 66 bloğa çıkarıldı.
- Sunucu tarafındaki vuruş/çevre koridoru yarı genişliği 7'den 8.5 bloğa, yarı yüksekliği 5'ten 6.5 bloğa çıkarıldı.
- Blok yıkımı silindiri aynı geometriyi izliyor; teorik ofset sayısı yaklaşık 11.9 bin konuma çıkarıldı ve yıkım işleme sınırı 25 bin olarak ayarlandı.
- Işının mor dış katmanları genişletildi; beyaz çekirdek korunuyor.
- Çarpışma koronasının yarıçapı ve dışa yayılan enerji kolları büyütüldü.
- Afterimage/çarpışma noktası yeni ışın uzunluğuyla aynı konuma taşındı.
- Var olan oluşum aşaması, mavi-kırmızı birleşme, tek vuruşluk hasar akışı ve ses tetik sırası değiştirilmedi.

### Test durumu
Gerçek oyunda ışın görseli, hedef çarpışmaları, tek vuruş davranışı ve blok yıkımının animasyonla hizası henüz doğrulanmadı.

## 4. Cosmic Atomic

### Değiştirilen dosya
- `src/main/java/com/example/minichaos/ultimate/AtomicManager.java`

### Yapılanlar
- Blok yıkımı yatay yarıçapı 38'den **338 bloğa** çıkarıldı. Bu yaklaşık 676 blok çapında bir alanı ifade ediyor.
- Önceden sınırlı 3D ofset bulutu kullanan yaklaşım yerine, gerçek dünya yüzey yüksekliğini okuyan 2D sütun listesi kullanılıyor.
- Her sütunun derinliği merkezde en fazla 46 blok olacak şekilde belirleniyor; yarıçapın dışına doğru kademeli olarak azalıyor ve dış sınırda ince bir kesimle tamamlanıyor.
- Yıkım, istemci sinematiği bittikten sonra da bağımsız sunucu arazi işi olarak devam edebiliyor.
- Bloklar loot/item entity üretmeden kaldırılıyor; block entity, çok sert ve kırılamaz bloklar korunuyor.
- **6500 hasar, 48 blokluk canlı varlık etki yarıçapı, enerji tasarımı, renkler, animasyon, kamera ve ses dosyaları değiştirilmedi.**

### Önemli dünya/chunk sınırı
İşlem 338 blokluk dairenin bütün sütunlarını geziyor; ancak sunucunun hâlihazırda yüklemiş olduğu chunk'lara müdahale ediyor. Yeteneğin ortasında 1000'den fazla chunk'ı zorla yükleyip dünyayı kilitlememek için yüklenmemiş chunk'lar otomatik açılmıyor. Bu nedenle 338 bloğun tamamında kesintisiz krater görebilmek için ilgili alanların oyun/sunucu tarafından yüklenmiş olması gerekir.

### Test durumu
Gerçek dünyada 338 blokluk kraterin tamamlanma süresi, yüklenmiş chunk sınırı, arazi yüksekliği farkları ve sunucu davranışı henüz Minecraft içinde test edilmedi.

## Korunanlar

- Mod ID, Forge 1.20.1 ve Java 17 hedefi değişmedi.
- Chaos Orb kayıtları ve tarif dosyaları değiştirilmedi.
- Creative tab ve diğer yetenek kayıtları değiştirilmedi.
- Cosmic Atomic'ın görsel/ses sistemi ve 6500 hasarı değiştirilmedi.

## Genel doğrulama durumu

| Kontrol | Sonuç |
|---|---|
| Kaynak arşivi açma ve değiştirme | Yapıldı |
| Gate of Babylon portal/silah eşleme testi | Başarılı (bağımsız Java testi) |
| Kaynaklarda sözdizimi taraması | Java parser hatası görülmedi; bağımlılıklar olmadan derleme yapılamadı |
| Gradle derlemesi | Yapılamadı; ortamda Gradle ve `gradlew` yok, dağıtım indirme bağlantısı çözümlenemedi |
| Minecraft gerçek oyun testi | Yapılmadı |
| Görsel kabul testi | Bekliyor |

**Bu paket bir kaynak güncellemesi adayıdır; derleme ve gerçek oyun testleri tamamlanmış bir sürüm olarak değerlendirilmemelidir.**
