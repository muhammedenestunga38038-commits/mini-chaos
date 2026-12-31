# MINI CHAOS REV28 — HOLLOW PURPLE & COSMIC ATOMIC GÖRSEL DÜZELTMESİ

## Proje bilgileri
- Baz sürüm: Rev27
- Minecraft: Forge 1.20.1
- Hedef Java: 17
- Mod ID: `mini_chaos`
- Bu revizyonda değişen alanlar: Hollow Purple renderer/shader/ışın çarpışma sınırı ve Cosmic Atomic patlama renderer/shader.

## 1. Hollow Purple

### Rev27'de tespit edilen sorun
- Sunucu tarafındaki `BEAM_MAX_RADIUS` 10,6 bloktu.
- Renderer'daki dış enerji katmanları başlangıçta 10,15 ve 7,15 blok yarıçapına ulaşıyordu.
- İlerleyen enerji cephesinde 6,15 blok yarıçaplı bir dış küre kullanılıyordu.
- Çok yüksek frekanslı mikro-filament, damar ve parlaklık hesapları additive blending ile birleşince yüzey yoğun, beyaza yakın ve aşırı büyük görünüyordu.

### Rev28 değişiklikleri
- Işın gövdesi 3B, katmanlı ve konik yapıda bırakıldı; dış kılıf yaklaşık 2,08 blok, ana gövde 2,25 blok, ilerleyen ön çekirdek 2,42 blok yarıçapına göre düzenlendi.
- Ön cephedeki dış küre 6,15 bloktan 2,42 bloğa indirildi. Dış halkalar, ark elektrikleri, streamer'lar ve yan filamentler aynı daha dar silüete göre küçültüldü.
- Yüzeydeki çok sık mikro çizgiler azaltıldı; daha geniş mor plazma bulutları, daha seyrek enerji damarları ve daha kontrollü alpha/parlaklık kullanıldı.
- `HollowPurpleManager` içindeki sunucu çarpışma ve blok temizleme yarıçapı yeni görsel ölçeğe uyarlandı. Ana çarpışma yarıçapı boyunca 0,14 → 2,42 blok ilerler; dış/ikincil katmanlar 0,92 → 2,08 ve 0,62 → 1,54 blok aralığındadır.
- Işının 66 blokluk menzili, 34 tick'lik görünür cephe ilerlemesi, 35 saniyelik genel sinematik akış ve `HOLLOW_DAMAGE` ayarı değiştirilmedi.

## 2. Cosmic Atomic

- `AtomicManager` değiştirilmedi. Hasar darbeleri, hasar ayarı, 100 blokluk arazi yarıçapı ve mevcut sunucu taraflı arazi işleme sistemi korunur.
- Patlamanın merkezine karanlık mor kontrol katmanı, mor plazma kabuğu ve soluk beyaz-lila çekirdekten oluşan daha okunaklı bir yapı eklendi.
- Büyük dış kabuk daha transparan ve daha yuvarlak olacak şekilde düzenlendi. 100 blokluk basınç dalgası korunurken merkezdeki kabuk daha kontrollü kaldı.
- Tendril, zemin çatlağı ve dış ışın yoğunluğu azaltıldı; şok dalgalarının alpha değerleri dengelendi.
- Dikey enerji kolonu korundu ancak yüksekliği ve parlaklık süresi daha dengeli hale getirildi.
- Atomic shader'da mikro-ridge/filament yoğunluğu ve maksimum alpha azaltıldı; mor kütlenin beyaz çizgilerle tamamen kaplanması önlenmeye çalışıldı.

## 3. Korunan sistemler
- Unlimited Blade Works saldırı sistemi ve 42 dekoratif kılıç dosyaları değiştirilmedi.
- Muyi Plush model/renderer dosyaları değiştirilmedi.
- Cosmic Atomic hasar ve arazi yöneticisi (`AtomicManager`) değiştirilmedi.
- Mod ID, Forge hedefi, kayıtlar ve diğer yetenekler değiştirilmedi.

## 4. Kontrol ve test durumu

### Bu ortamda yapılan kontroller
- ZIP arşiv bütünlüğü kontrol edildi.
- Değişen üç Java dosyasında ayraç/parantez dengesi kontrol edildi.
- Hollow Purple render yarıçapları ile sunucu çarpışma yarıçapları kaynak düzeyinde karşılaştırıldı.
- İki shader descriptor JSON dosyası ayrıştırıldı.
- AtomicManager, UnlimitedBladeWorksManager, MuichiroPlushModel ve MuichiroPlushRenderer dosyalarının Rev27 ile aynı kaldığı doğrulandı.
- `javac` ile kaynak çözümleme denemesi yapıldı; ancak Minecraft/Forge ve Mojang sınıfları için derleme bağımlılıkları mevcut değildi. Derleme hata listesinde Java sözdizimi hatası görünmedi; bu, gerçek derleme başarısı değildir.

### Yapılamayan kontroller
- Ortamda Gradle, `gradlew`, ForgeGradle önbelleği ve shader derleyicisi bulunmadı. Yüklü Java 21; projenin hedefi Java 17.
- Minecraft içinde GPU/render testi ve oyun içi animasyon/performans testi yapılamadı.

**Sonuç:** Rev28, kaynak düzeyinde görsel ve hitbox ölçüsü düzenlemesidir. Forge derlemesi veya Minecraft oyun içi testi geçmiş olarak sunulmaz. Son kabul için GitHub Actions derlemesi ve oyunda Hollow Purple + Cosmic Atomic testi gereklidir.
