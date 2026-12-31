> **TARİHSEL BELGE:** Bu rapor, Gate of Babylon'ın kaynakta bulunduğu önceki bir sürüme aittir. Güncel kaynakta Gate of Babylon kaldırılmış ve üçüncü ultimate yuvası Unlimited Blade Works — Reality Marble ile değiştirilmiştir. Güncel kapsam/doğrulama için `RELEASE_READINESS_REPORT_TR.md` dosyasına bakın.

# Mini Chaos — 9/10 kalite hedefli revizyon raporu

**Proje:** Mini Chaos  
**Hedef:** Minecraft Forge 1.20.1 · Java 17  
**Mod ID:** `mini_chaos`  
**Kapsam:** Muyi Peluş, Gate of Babylon, Hollow Purple ve Cosmic Atomic  

> Bu belge yapılan kaynak değişikliklerini ve doğrulanabilen kontrolleri kaydeder. 9/10 bir kalite hedefidir; gerçek oyun içi görüntü, GPU shader derlemesi ve Forge derlemesi yapılmadan bu puanın elde edildiği iddia edilmez.

## 1. Muyi Peluş

- Açık göz, gülümseme, göz kırpma ve göz kırparken gülümseme yüz atlasları 256×256 olarak yeniden üretildi.
- Turkuaz iris, koyu pupil, iris ışık çizgileri, çift göz parlaması, kirpik, kaş, pembe yanak, küçük burun ve ağız ayrı çizim katmanlarıyla işlendi.
- Yüz dokusu kavisli kafa yüzeyine UV ile sarılmaya devam eder; düz bir billboard değildir.
- Ön üniforma atlası 256×256 kumaş, dikiş, düğme ve turkuaz arma ayrıntılarıyla yenilendi.
- Yan/arka üniforma atlası 256×256 yüksek çözünürlüklü dikiş ve kumaş dokusuyla yenilendi; gövdenin yalnızca ön yüzü kaplı kalmaz.
- Render geometrisinde saç tutamları, arka saç kademeleri, kakül ve taç lifleri artırıldı. Kıyafet dikişleri, kol manşeti ve el boğumları eklendi.
- Hafif nefes alma, kafa salınımı, saç dalgası ve yüz ifadesi döngüsü korunur.

**Sınır:** Model hâlâ Minecraft renderer içinde prosedürel eğri/ellipsoid ağlardan oluşturulur. Harici DCC aracıyla hazırlanmış rig'li, normal-map/PBR materyalli bir karakter modeli değildir. Model katman iskeleti tamamen değiştirilmemiştir.

## 2. Gate of Babylon

- Portal sayısı **32** olarak sabitlendi; dört derinlik yayı, farklı yükseklikler, yatay sapmalar, açılar, boyutlar ve açılma gecikmeleri bulunur.
- Dört dalga × sekiz silah = 32 atış; her portal kimliği bir kez kullanılır.
- Silah türleri: kraliyet kılıcı, mızrak, ok ve boyutsal mızrak. Her tür için ayrı uzunluk/genişlik ve farklı prosedürel siluet bulunur.
- Silah, ilk çıkış bölümünde kendi portal normalini takip eder; ardından hedef koridoruna yumuşak eğriyle yönelir.
- İstemci render ve sunucu çarpışması ortak `GateProjectileLayout` hesaplarını kullanır.
- Portal açılma gecikmeleri, uçuş izleri, silah darbe bildirimi ve dalga düzeni korunur.

**Sınır:** Silahlar ayrıntılı özel prosedürel ağlar olsa da el yapımı yüksek poligonlu harici model dosyaları değildir. Portalın iç yüzeyi ve isabet görüntüsü gerçek oyun testinde kontrol edilmelidir.

## 3. Hollow Purple

- Mavi ve kırmızı enerji kaynaklarının ayrı oluşması ve birleşerek mor-beyaz çekirdek hâline gelmesi korunur.
- Özel enerji shader'ına çok katmanlı gürültü, parlak damar, ince filament ve kenar ışığı katmanları eklendi.
- Vertex shader'da kamera-konum uniform'u kullanılarak enerji koordinatları dünya uzayına sabitlenir; kamera hareketinde desenin kamera-yerel koordinatlarla kayması önlenmeye çalışılır.
- Çarpışma finalinde asimetrik kırılma ışınları, içe kapanan parlak kabuk ve ek halka kullanılır.
- 66 blok ışın uzunluğu, 2.500 varsayılan hasar, hedef başına tek vuruş ve çoklu hedef davranışı korunur.

**Sınır:** Bu özel dünya-uzayı shader'ı tam ekran post-process değildir. Arka plan Minecraft görüntüsünü gerçek refraksiyonla örnekleyip bükmez. Shader'ın sürücüde derlenmesi ve kamera hareketiyle görsel testi henüz yapılmadı.

## 4. Cosmic Atomic

- Arazi yıkımı **100 blok yarıçap / 200 blok çap** olarak ayarlandı; önceki 338 blok değeri kaldırıldı.
- 100 blokluk dairesel X/Z alanında **31.417** sütun hesaplanır.
- Kraterin merkez derinliği en fazla **46 blok**; radyal profil dışa doğru kademeli azalır.
- Varlık etki yarıçapı ayrı olarak **48 blok**, varsayılan hasar **6.500** olarak korunur.
- Patlama dalgası görsel yarıçapı 100 bloğa, artçıl halka yaklaşık 112 bloğa genişletildi.
- Enerji shader'ı dünya koordinatlarını kullanacak şekilde kamera konumuyla sabitlenir.
- Arazi işleme sunucu tarafında 6.000 blokluk tick bütçeleriyle yürütülür. Yüklenmemiş chunk'lar zorla yüklenmez; doğal olarak yüklenmeleri için beş dakika boyunca tekrar denenir.

**Sınır:** Beş dakika içinde yüklenmeyen chunk'lar değiştirilmeden bırakılır. Dünya sınırı dışındaki konumlar, koruma/Block Entity bulunan bloklar ve kırılamayan bloklar da korunur. Bu nedenle kraterin tüm dairesi ancak ilgili chunk'lar yüklenmişse tamamlanır.

## Değiştirilen ana dosyalar

- `ultimate/AtomicManager.java`
- `client/AtomicRenderer.java`
- `client/AtomicShader.java` (yükleyici korunur; shader uniform bağlantısı renderer'da)
- `ability/GateProjectileLayout.java`
- `client/GateOfBabylonRenderer.java`
- `client/HollowPurpleRenderer.java`
- `shaders/core/hollow_purple.vsh`, `hollow_purple.fsh`, `hollow_purple.json`
- `shaders/core/atomic_energy.vsh`, `atomic_energy.fsh`, `atomic_energy.json`
- `client/MuichiroPlushRenderer.java`
- `block/muichiro_plush/face_*.png`, `uniform_front.png`, `uniform_side.png`
- `lang/tr_tr.json`, `lang/en_us.json`

Mod ID, Forge/Minecraft hedefi, kayıt sistemi ve diğer yeteneklerin kimlikleri değiştirilmedi.

## Doğrulama

| Kontrol | Sonuç |
|---|---|
| 100 blok yarıçaplı disk sütun hesabı | 31.417 — eşleşti |
| 32 portal koordinatı | 32 benzersiz konum |
| Dört dalgada portal kullanımı | 32 benzersiz ID, tekrar yok |
| Silah dağılımı | Dört silah sınıfının tamamı mevcut |
| JSON kaynakları | 10 dosya geçerli JSON |
| PNG kaynakları | 23 dosya açılıp doğrulandı |
| Yeni yüz/ön üniforma atlasları | 256×256 |
| Yan üniforma atlası | 256×256 |
| Shader CameraPos uniform eşleşmesi | İki shader için JSON/vertex bağlantısı kontrol edildi |
| 338 blok eski arazi sabiti | Ana kaynaklarda bulunmadı |
| Forge Gradle derlemesi | Yapılamadı; arşivde Gradle Wrapper yok, ortamda Gradle/Java 17 ve Forge bağımlılıkları yok |
| GPU shader derlemesi | Yapılamadı; GLSL derleyicisi ve oyun istemcisi yok |
| Minecraft oyun içi test | Yapılmadı |

## Son değerlendirme

Bu revizyon 9/10 kalite hedefi için daha tutarlı bir kaynak tabanı oluşturur; ancak bu puanın gerçekten karşılandığı henüz doğrulanmış değildir. Özellikle Muyi'nin arka/yan görünüşü, Gate silahlarının portal çıkışları, Hollow Purple shader'ın GPU'da görünümü ve Cosmic Atomic kraterinin gerçek chunk koşullarındaki tamamlanması oyun içinde denenmelidir.
