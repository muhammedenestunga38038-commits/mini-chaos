# MINI CHAOS — REV28 Complete Quality Upgrade (Kaynak Revizyon Raporu)

**Taban:** `MiniChaos_Rev28_HollowPurple_CosmicAtomic_Visual_Fix.zip`  
**Hedef:** Minecraft Forge 1.20.1 · Forge 47.2.0 · Java 17 · Mod ID `mini_chaos`  
**Teslim:** Kaynak kod arşivi; doğrulanmış oyun içi build değildir.

## Önemli test notu

Bu çalışma kaynak kod düzeyinde düzenleme ve statik kontrol içerir. Ortamda Gradle, Gradle Wrapper, Forge/Minecraft bağımlılık sınıf yolu ve Java 17 çalışma ortamı bulunmadığından Forge derlemesi çalıştırılamadı. Minecraft başlatılamadığı için hiçbir oyun içi kabul testi geçmiş olarak işaretlenmemiştir. `javac --release 17` ile yapılan sözdizimi taraması Minecraft/Forge sınıflarını bulamadığından derleme değildir; Java sözdizimi hatası kalıbına uyan bir tanı bulunmadı.

## 1. Muyichiro Plush

- Dünya görünümünde yüz, saç katmanları, kumaş hacimleri ve gövde meshleri özel piksel-uzayı geometriyle çizilir. Düz şapka/kep gibi okunan üst saç kapağı kaldırıldı; üst saç, farklı boyut ve açılarda üst üste gelen yuvarlak tutamlarla yeniden biçimlendirildi.
- Blok dünyası için pozitif Y ölçeği, destek yüzeyinin hemen üstünde ayak başlangıcı ve blok varlığı render sınırı mevcut düzen içinde korunur.
- Elde tutma ve GUI için `BlockEntityWithoutLevelRenderer` tabanlı ayrı bir item-render yolu eklendi. Sağ/sol birinci ve üçüncü şahıs, GUI, sabit, yerde ve kafa bağlamları için ayrı ölçek/konum/dönüşüm dalları tanımlandı.
- Göz kırpma, gülümseme, nefes, baş hareketi ve saç salınımı animasyonları korunur.

**Kapsam sınırı:** Bu revizyon, tüm model hiyerarşisini tamamen sıfırdan ayrı bir rig olarak yeniden yazmış değildir. Rev28'deki `MuichiroPlushModel` pivot iskeleti kullanılmaya devam eder; renderer'ın dünya geometrisi ve saç tacı yeniden düzenlenmiş, item görünümü için ayrı bağlam dönüşümleri eklenmiştir. Bu nedenle kullanıcının “mevcut model iskeletini de kullanma” şartı tam karşılanmış sayılmaz. Birinci/üçüncü şahıs ve GUI görünümleri Minecraft içinde test edilmelidir.

## 2. Hollow Purple

- Görsel ana saldırı, ince uzun lazer yerine sabit boyutlu, katmanlı mor-beyaz 3B küre şeklinde çizilir. Dört kesişen dönen torus, iç enerji lifleri ve küreye bağlı yaklaşık 3.8 blokluk kısa/konik iz kullanılır.
- Mavi ve kırmızı enerji oluşumu, yaklaşma/birleşme ve mor çekirdeğe geçiş evreleri korunur.
- İstemci paketi sunucunun gerçek mermi mesafesini, durma durumunu ve darbe yaşını taşır; istemci bu değerlerle görsel konumu eşler.
- Sunucu mermi merkezinin önceki ve yeni konumu arasında süpürme yapar; küresel hacim için merkez ışını ve radyal blok ışınlarıyla duvar kontrolü uygular.
- Canlı hedefler genişletilmiş AABB üzerinden kontrol edilir. Temas noktası için ayrıca görüş hattı kontrolü yapılır. Her hedef UUID'si bir kullanım içinde tek kez hasar alır.
- Mermi durduğunda yaklaşık 8.6 blok yarıçaplı tek seferlik bitiş darbesi uygulanır. Mermi yolunda zaten hasar alan hedefler bu ikinci alandan hariç tutulur; bitiş alanı da blok görüş kontrolü uygular.
- Arazi temizliği sunucu tarafında, sınırlı blok bütçesiyle ve yalnızca yüklü chunk'larda çalışır; blok varlıkları ve kırılamaz bloklar atlanır. Zorla chunk yükleme yapılmaz.

## 3. Cosmic Atomic ve alan dalgası

- Patlama çekirdeğinin kompakt başlangıcı, büyüyen basınç alanı, dikey enerji kolonu ve şok dalgası geçişi görsel olarak daha aşamalı çizilir.
- Patlama sonrası ilk 26 tick boyunca kalan kabuk/tendriller/çatlaklar/ışınlar sönümlenerek devam eder; sonrasında artçı halkalar daha küçük alana çekilir ve kalıntılar kademeli kaybolur.
- Kamera dönüşü 12 tick'lik easing ile yapılır; FOV ve oyuncu model pozları geri yüklenir. Dünya/oyuncu geçişi veya callback kesintisi gibi durumlarda acil restore yolu korunur.
- Alan dalgası şartnamesindeki “room boundary” ifadesi, bu projede Cosmic Atomic'in 100 blok yarıçaplı alan/zemin şok dalgası olarak yorumlandı. Dalga yarıçapı, maksimum deformasyon payı dahil 100 blok sınırının dışına taşmayacak şekilde sınırlandı. Artçı halkalar ve çatlaklar da aynı alanın içinde tutulur.
- `AtomicManager` hasar koduna dokunulmadı: 200 tick salım, her 10 tick'te bir darbe olmak üzere 20 darbe/10 saniye korunur. Yapılandırılmış toplam hasar bütçesi bu 20 darbeye bölünür.
- Mevcut timeline 200 tick hazırlık + 200 tick salım + 100 tick artçı (toplam 25 saniye) olarak korunmuştur; süre kısaltılmadı. Görsel geçiş ve kamera dönüşü bu aşamalar içinde yumuşatıldı. Daha kısa toplam süre beklentisi varsa ayrıca uygulanıp test edilmelidir.

## 4. Unlimited Blade Works

- 42 dekoratif kılıç her VFX kalite seviyesinde çizilir; saldırı kılıçları ayrı sunucu taraflı uçuş kayıtlarıdır.
- Sunucu, renderer ile aynı golden-angle konum formülünü ve aynı heightmap Y ofsetini kullanır. Böylece saldırı mermisi, görünen dekoratif kılıcın konumundan çıkar. Yüklü olmayan chunk'lar zorla açılmaz.
- Beş salvo, her salvola üç ayrı kılıç olacak şekilde toplam 15 saldırı kılıcı üretir. Farklı dekoratif kaynak indeksleri, yükseklik/yön sapmaları, hız bantları ve kademeli çıkış gecikmeleri kullanılır.
- Paket, kaynak dekoratif kılıcın indeksini de taşır. Eşleşen dekoratif kılıç saldırı kılıcı yükselip uzaklaştıkça kısa süreli solar; bu görselde kılıcın belirli dekoratif konumdan ayrıldığını gösterir.
- Kılıç ucu hareket yönünde öndedir; kabza arkada kalır. Çarpışma yalnızca mermi kök noktasını değil, görünür bıçağın uzunluğu boyunca yedi eşlenmiş istasyonun süpürmesini kontrol eder. Aynı istasyonlar için ayrı blok ışın kontrolleri uygulanır.
- En erken blok teması, hedef AABB teması ve ayrı görüş hattı kontrolü kullanılır. Başarılı hasar ilk temas sonrası kılıç tüketilir. Hasar reddedilirse kılıç uçuşuna devam eder.
- Hasar bütçesi: 14 × 123.333 + 1 × 123.338 = **1850.000 ham hasar**. Bu değer zırh/direnç öncesi saldırı bütçesidir; Minecraft savunmaları hedefin gerçek can kaybını düşürebilir. Her kılıç hasarı yalnızca gerçek çarpışmada uygular.
- Ağ paketi alanları genişletildiği için SimpleChannel protokol sürümü `14` yapıldı.

## 5. Korunan sistemler ve dosya kapsamı

- Mod ID, Forge/Minecraft hedef sürümü, item registry ID'leri, ana yetenek kayıtları ve ilgisiz dosyalar korunur.
- Cosmic Atomic'in 10 saniyelik sürekli hasar yöneticisi değiştirilmedi.
- Rev28 tabanına göre **14 mevcut Java dosyası değiştirildi, 2 yeni Java dosyası eklendi, kaynak dosyası silinmedi**. Ayrıca bu rapor eklendi.
- Eklenen sınıflar: `client/MuichiroPlushItemRenderer.java`, `item/MuichiroPlushItem.java`.
- Değiştirilen ana sistemler: Atomic kamera/renderer; Hollow Purple kamera/renderer/VFX/manager/paket; Plush renderer/item kaydı; UBW renderer/VFX/manager/paket; ağ protokolü.

## 6. Gerçekleştirilen kontroller

| Kontrol | Sonuç |
|---|---|
| Kaynak Java sözdizimi taraması (`javac --release 17`, Forge sınıf yolu olmadan) | Parser benzeri sözdizimi tanısı bulunmadı; **derleme değildir** |
| Resource JSON dosyaları | 10 dosya okundu, 0 JSON hatası |
| UBW hasar tablosu | 15 giriş, toplam 1,850,000 milli-hasar = 1850.000 |
| UBW `float` sıralı toplam | 1850.0 |
| UBW saldırı düzeni | 5 salvo × 3 kılıç = 15 |
| UBW dekoratif kılıç sayısı | 42 |
| Cosmic Atomic salım | 200 tick / 20 darbe / 10 saniye |
| Kaynak dosyası silinmesi | 0 |
| Gradle/Forge derlemesi | Yapılamadı: Gradle ve wrapper yok; Java 17 kurulu değil |
| Minecraft oyun içi testleri | Yapılmadı |

## 7. Oyun içinde hâlâ doğrulanması gerekenler

- Plush'ın dünya, GUI, birinci/üçüncü şahıs sağ/sol el görünümleri; gerçek blok kenarları ve farklı yüksekliklerde klips/zemin testi.
- Hollow Purple küresinin animasyon sırasında görüntü-kapsül eşleşmesi, duvar çarpışması, hedef hasarı ve arazi etkileşimi.
- Cosmic Atomic kamera dönüşü ve efekt sonlanmasının gerçek FPS/render koşullarında akıcılığı; şok dalgası sınırının farklı yönlerde görsel testi.
- UBW'de 15 kılıcın tümünün 42 kaynak kılıçtan görünür ayrılması, hareketli/çoklu hedeflerde isabet, duvar engeli ve 15 hit toplamı.
- Dedicated server/iki istemci senkronizasyonu, paket protokolü ve performans.

**Sonuç:** Bu ZIP bir kaynak kod revizyonudur. Derlenmiş JAR veya oyun içinde test edilip kabul kriterlerini geçtiği kanıtlanmış bir teslim değildir.
