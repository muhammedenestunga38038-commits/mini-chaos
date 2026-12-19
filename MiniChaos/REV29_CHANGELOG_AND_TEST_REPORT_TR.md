# Mini Chaos — Rev29 değişiklik ve doğrulama raporu

**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`

> Bu arşiv güncellenmiş kaynak projedir. Forge derlemesi yapılmadığı için kurulabilir `.jar` içermez. Oyun içi test yapılmadı.

## 1. Değiştirilen dosyalar

- `src/main/java/com/example/minichaos/client/HollowPurpleRenderer.java`
- `src/main/java/com/example/minichaos/client/HollowPurpleVfx.java`
- `src/main/resources/assets/mini_chaos/shaders/core/hollow_purple.fsh`
- `src/main/java/com/example/minichaos/client/AtomicRenderer.java`
- `src/main/java/com/example/minichaos/client/AtomicCinematicCamera.java`
- `src/main/resources/assets/mini_chaos/shaders/core/atomic_energy.fsh`
- `src/main/java/com/example/minichaos/client/MuichiroPlushModel.java`
- `src/main/java/com/example/minichaos/client/MuichiroPlushRenderer.java`
- `src/main/java/com/example/minichaos/block/MuichiroPlushBlock.java`
- `src/main/resources/assets/mini_chaos/textures/entity/plush_fleece_rev29.png` (yeni)

Rev28 tabanına göre 9 mevcut dosya değiştirildi ve 1 yeni doku eklendi. Kaynak dosyası silinmedi.

## 2. Hollow Purple

- Görsel sunum, düz/uzun ışın yaklaşımı yerine hareket boyunca biçimini koruyan katmanlı küresel hacim, farklı düzlemlerde dönen 3B torus halkaları, yüzeye yakın enerji yayları ve kısa kuyruk olarak düzenlendi.
- Eski, kullanılmayan uzatılmış beam-skin mesh üreticisi ve ona özel yardımcı geometri kodu kaldırıldı.
- Yüksek frekanslı gürültü ve aşırı beyaz parlamayı azaltan, daha yumuşak bulutsu enerji shader'ı eklendi. Blue/Red oluşum aşamasında kaynak renkleri korunur; birleşmeden sonra mor-beyaz plazma öne çıkar.
- Önemli senkronizasyon düzeltmesi: istemcideki mutlak 35 saniyelik cast saati, mermi başlangıcı olan 420 tick'ten çıkarılmadan hareket eğrisine veriliyordu. Bu, merminin istemcide ilk karede menzilin sonuna sıçramasına neden olabilirdi. Görsel mesafe artık sunucudaki 34 tick'lik mermi hareket saatiyle eşlenir.
- `HollowPurpleManager` değiştirilmedi. Kod incelemesinde mevcut sunucu taraflı hareketli küre, swept collision, ayrı blok clip kontrolü, hedef başına tek isabet kaydı, tek terminal patlama hasarı ve güvenli arazi işi korundu.
- Mevcut hasar, menzil, bekleme süresi, aşama süreleri ve ses tetikleyicileri değiştirilmedi.

## 3. Cosmic Atomic

- Son patlamadan sonraki 100 tick'lik aftermath yeniden düzenlendi: dış darbe halkaları, içe doğru yerleşen halkalar, kısa süre kalan enerji damarları ve sönümlenen kalıntı çekirdek aynı kapanış eğrisine bağlandı.
- Enerji shader'ı aşırı gürültülü/parlak görünümden daha yumuşak, katmanlı mor-lila plazmaya çevrildi.
- Kamera dönüş rampası 12 yerine 16 tick'e yayıldı; kaynak ve kamera dönüşü aynı restore akışını kullanmaya devam eder.
- `AtomicManager` ve hasar konfigürasyonu değiştirilmedi: mevcut salım 200 tick (10 saniye), 10 tick aralıklarla 20 sunucu hasar darbesi. Varsayılan toplam hasar bütçesi 6500 olarak korunur (varsayılan darbe 325); yapılandırma değeri değişirse darbe miktarı onun üzerinden hesaplanır.
- Arazi yarıçapı, yüklenmemiş chunk'ları zorla yüklememe ve blok işleme bütçesi davranışları değiştirilmedi.

## 4. Muichiro esintili peluş

- Eski renderer içindeki eski yüz/saç çizimi yerine yeni, ayrı kafa ve saç pivotlarına sahip bir rig ve yeni yüz/saç/gövde geometrisi yazıldı.
- Büyük chibi kafa, simetrik turkuaz gözler, pembe yanaklar, küçük ağız, katmanlı koyu saç, turkuaz saç uçları, küçük tokalar, koyu üniforma ve üç altın düğme eklendi.
- Yumuşak elips mesh'leri ve hafif lifli fleece dokusu kullanılır. Doku: `textures/entity/plush_fleece_rev29.png`.
- Dünya render'ı pozitif Y ölçeği ve blok yüzeyinin hemen üstündeki ayak tabanı ile yerleştirilir; blok seçme/çarpışma şekli yeni silüete göre güncellendi.
- GUI, sabit eşya, yere düşmüş eşya, birinci şahıs sağ/sol el, üçüncü şahıs sağ/sol el ve baş bağlamları için ayrı eşya dönüşümleri tanımlandı. Eşya render'ı dünya blok render'ından ayrı `renderItem` yolunu kullanır.
- Nefes, kafa salınımı, saç hareketi, göz kırpma ve küçük ifade değişimleri eklendi.
- Bu model oyun içinde farklı açılardan doğrulanmadı. Zemin teması, el kapatması ve GUI kadrajı için oyun testi hâlâ gerekir.

## 5. UBW ve diğer mevcut sistemler

- `UnlimitedBladeWorksManager`, UBW renderer/VFX ve ilgili ağ paketleri bu revizyonda değiştirilmedi. Bu nedenle Rev28'deki UBW davranışı korunur; yeni altın portal görselleri veya saldırı kılıcı davranışına yönelik bir onarım bu pakette yapılmış değildir.
- Ability selection kodundaki mevcut üç ultimate seçimi, tuş/kontrol bağlantıları ve cooldown değerleri korunmuştur: Atomic 90 saniye, Hollow Purple 60 saniye, UBW 120 saniye.
- Diğer kayıtlar, item'lar, sesler, mod konfigürasyonu ve hasar yöneticileri değişiklik listesinde değildir.
- Ayrı bir oda sınırı dalgası sınıfı/renderer'ı kaynak ağacında belirlenemedi. Cosmic Atomic'in mevcut şok dalgası geometrisi ise 100 blokluk fiziksel alana göre clamp edilir. Bu bulgu, kullanıcının tarif ettiği bağımsız oda dalgasının düzeltildiği anlamına gelmez.

## 6. Yapılan otomatik kontroller

| Kontrol | Sonuç |
|---|---|
| Kaynak farkı / değişen dosyalar | 9 değişen + 1 yeni doku; kaynak silinmedi |
| Kaynak JSON dosyaları | 10 dosya parse edildi; hata yok |
| PNG kaynakları | 24 PNG doğrulandı; hata yok |
| Yeni fleece doku | 192×192 RGBA olarak açıldı |
| Değişen Java dosyaları — Java 17 parser modu | Parser/sözdizimi tanısı yok |
| Java tam derlemesi | Yapılamadı: Minecraft/Forge bağımlılıkları mevcut değil |
| Gradle derlemesi | Yapılamadı: `gradle` komutu ve `gradlew` wrapper'ı yok |
| Java 17 toolchain | Bulunamadı; ortamda Java 21 var |
| GLSL derleyici doğrulaması | Yapılamadı: `glslangValidator`/`glslc` kurulu değil |
| Minecraft oyun testi | Yapılmadı |

`javac --release 17` ile yapılan deneme, eksik Minecraft/Forge bağımlılıkları nedeniyle sınıf çözümlemesinde başarısız oldu; yalnızca değiştirilmiş Java dosyalarında parser/sözdizimi tanısı görülmedi. Bu, başarılı Java/Forge derlemesi değildir.

## 7. Oyun içinde doğrulanması gerekenler

- Hollow Purple: mavi/kırmızı birleşme, kürenin sürekli 3B hacmi, kısa iz, duvar teması, hasar ve blok etkileşiminin aynı noktada bitmesi.
- Cosmic Atomic: yeni aftermath, 16 tick kamera dönüşü, 10 saniyelik hasar darbelerinin gerçek hedeflerdeki davranışı.
- Peluş: dünya, GUI, birinci/üçüncü şahıs ve sol/sağ el kadrajları; blok yüzeyi, merdiven/yarım blok ve farklı zemin koşulları; göz kırpma ve saç hareketi.
- UBW: Rev28'deki durum değişmeden bırakıldı; kullanıcı tarafından tarif edilen yeni portal görünümü bu sürümde uygulanmadı.
- Ayrı oda dalgası: kaynakta bağımsız uygulama belirlenemediği için oyun içi doğrulama maddesi açık.

## 8. Derleme ve JAR durumu

Bu ortamda Java 17 + ForgeGradle derleme ortamı yok ve ağdan Gradle/Forge bağımlılığı indirilemiyor. Bu nedenle `Mini_Chaos_Rev29.jar` üretilmedi. Sahte/placeholder JAR eklenmedi.

Java 17 ve ForgeGradle bağımlılıkları olan bir geliştirme ortamında proje kökünde:

```bash
gradle clean build --no-daemon
```

Başarılı derlemede JAR, `build/libs/` altında üretilir. Bu komutun başarılı olduğu burada iddia edilmemektedir.
