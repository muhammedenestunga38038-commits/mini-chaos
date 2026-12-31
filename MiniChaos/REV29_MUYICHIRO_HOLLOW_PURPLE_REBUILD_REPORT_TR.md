# Mini Chaos — Muyichiro Plush + Hollow Purple Rebuild

**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`  
**Baz:** Son Hollow Purple Six-Stage kaynak paketi  
**Kapsam:** Yalnızca Muichiro Plush modeli/render yolu ve Hollow Purple istemci sunumu/animasyon sistemi.

## 1. Muichiro Plush — yeni model ve eski modelin temizlenmesi

- `MuichiroPlushModel.java` ve `MuichiroPlushRenderer.java` yeni hiyerarşik pivot düzeni ve özel 3B geometriyle yeniden yazıldı.
- Onaylanan Muichiro referansının yüz bölgesi kırpılarak açık göz, kırpma ve gülümseme yüz dokularına dönüştürüldü. Saç perçemi, göz biçimi, turkuaz irisler, pembe yanaklar ve küçük ağız bu referansın görünüşünü taşır.
- Büyük chibi kafa, oturur küçük gövde, yuvarlak bacak/ayaklar, kısa kollar, koyu üniforma, altın düğmeler, katmanlı siyah-lacivert saç, mint uçlar ve iki turkuaz toka ayrı 3B parçalarla çizilir.
- Dünya görünümü ve eşya görünümü aynı dönüşümü paylaşmaz. GUI, yerde, birinci/üçüncü şahıs sağ/sol el ve kafa bağlamları için bağımsız dönüşümler bulunur.
- **Önemli kök neden düzeltmesi:** Önceki özel renderer, model-piksel koordinatlı `ModelPart` pivotlarını önceden ölçeklenmiş PoseStack üzerinde `translateAndRotate` ile uyguluyordu. Bu, pivot ofsetlerini ikinci kez 1/16 ölçekleyerek kafa/kol/saç pivotlarını olması gerekenden 16 kat daha küçük kaydırıyordu. Yeni `applyPivot` metodu piksel ofsetlerini mevcut dünya/eşya ölçeği altında bir kez uygular.
- Yüz UV yüzeyi dört köşeli QUADS olarak doğru sırada oluşturulur; yüz normali yerel ön yüze bakar. Bu, yüzün arka tarafta görünmesi/ön tarafta kaybolması riskini giderir.
- Blok seçme/çarpışma şekli tek ve kompakt hacimdir; render culling sınırı üst saç ve uzun tutamları kapsar.
- Eski kullanılmayan `textures/block/muichiro_plush/` dokuları, eski beyaz entity texture ve bunları referanslayan eski blok model geometrisi kaldırıldı. Blok model JSON artık yalnızca yeni fleece parçacık dokusunu bildirir.

## 2. Hollow Purple — animasyon ve renderer sıfırdan

Eski Hollow Purple world renderer/VFX akışı yerinde yamalanmadı; `HollowPurpleRenderer`, `HollowPurpleVfx` ve `hollow_purple.fsh` altı aşamalı tasarıma göre yeniden yazıldı.

1. **Blue:** Ayrı mavi çekim küresi ve içe akan halkalar.
2. **Red:** Ayrı kırmızı itme küresi ve dışa açılan enerji akışları.
3. **Birleşme:** İki kaynak aynı merkeze yaklaşır; beyaz-mor çekirdek kademeli büyür.
4. **Mor küre:** Hacimli, katmanlı küre, üç dönen 3B halka ve çevresel enerji yayları.
5. **Hareket:** Aynı çaplı küre dünya konumunda ilerler; kuyruk yaklaşık 2.25 blokluk kısa bir wake ile sınırlıdır. Sürekli lazer/beam geometrisi çizilmez.
6. **Çarpışma:** Sunucunun bildirdiği son mesafede merkezlenmiş parlak çekirdek, büyüyen küresel kabuklar, halka ve radyal enerji kolları.

- Stage-local saat kullanılır; önceki küresel zaman hesabı nedeniyle merminin fırlatıldığı anda menzilin sonuna sıçrama hatası düzeltilir.
- Kamera ve oyuncu pozu da stage-local süreyi kullanır; Blue/Red ve sonraki sahnelerin kamera geçişleri birbirinin zamanını tüketmez.
- Sunucu tarafındaki `HollowPurpleManager` değiştirilmedi: hasar, mermi ilerlemesi, duvar/varlık çarpışması, 66 blok menzil, 139 tick uçuş süresi, blok etkileşimi ve 35 saniye yetenek akışı mevcut hâliyle korunur.
- `PROJECTILE_RADIUS` 2.42 blok olarak kalır; yeni görsel kürenin dış yarıçapı yaklaşık 2.18 bloktur.

## 3. Korunan sistemler

- Unlimited Blade Works kodu ve saldırı düzeni değiştirilmedi.
- Cosmic Atomic, kayıtlar, tuşlar, bekleme süreleri ve diğer yetenekler bu pakette değiştirilmedi.
- Hollow Purple server manager ve hasar/terrain yetkisi değiştirilmedi; yalnızca istemci renderer, VFX saat hesabı, shader ve kamera zamanlaması yenilendi.

## 4. Kontroller

- JSON kaynakları Python `json` parser ile kontrol edilir.
- PNG dokuları Pillow ile açılıp boyut/renk modu kontrol edilir.
- Java kaynakları `javac --release 17` parser aşamasından geçirilir. Bu kontrol Forge/Minecraft sınıfları olmadan tam derleme değildir.
- ZIP bütünlüğü `unzip -t` ile doğrulanır.

## 5. Sınırlar / test edilmemişler

- Minecraft 1.20.1 Forge istemcisi bu ortamda çalıştırılmadı; dünya, envanter, birinci şahıs, üçüncü şahıs ve shader görünümü oyun içinde doğrulanmadı.
- Gradle/Gradle Wrapper ve Forge bağımlılık cache'i olmadığı için gerçek Forge derlemesi ve JAR üretimi yapılmadı. **Bu nedenle JAR verilmez ve build başarılı olarak raporlanmaz.**
- Özellikle blok yönüne göre yüzün oyuncuya dönmesi, item elde yüzün ekrana bakması, saç/kol clipping'i, shader derlemesi ve çarpışma anındaki görsel eşzamanlılık oyun içinde test edilmelidir.

## 6. Referans dosyaları

`docs/reference/` altında kullanıcının onayladığı Muichiro görünüş referansı ve Hollow Purple altı aşama storyboard'u bulunur.
