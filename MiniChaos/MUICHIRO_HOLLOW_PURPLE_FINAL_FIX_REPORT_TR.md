# Mini Chaos — Peluş Overlay ve Hollow Purple Son Düzeltme Raporu

**Hedef:** Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`  
**Temel kaynak:** En son Muichiro/Hollow Purple rebuild kaynak paketi

## Bu pakette gerçekten değiştirilenler

### 1. Muichiro peluşu — kırmızı tint ve şekil düzeltmesi

- Önceki renderer'ın yüz, kumaş mesh'i ve dikiş vertex'lerinde `overlayCoords(0)` kullandığı tespit edildi. Bu değer `OverlayTexture.NO_OVERLAY` değildir ve modelin kırmızı overlay ile çizilmesine yol açabiliyordu. Üç vertex yazım yolu `OverlayTexture.NO_OVERLAY` olarak değiştirildi.
- Peluşun renklerinin orman/gölge aydınlatmasında gereğinden fazla kararmasını azaltmak için minimum render ışığı tam parlaklık seviyesine alındı.
- Eski `plush_fleece_rev29.png` dokusu kaldırıldı; yerine nötr renkli yeni `muichiro_plush_fleece.png` kumaş dokusu eklendi. Blok modelinin particle-texture yolu güncellendi.
- Alt gövde yeniden düzenlendi: iki bacak ve iki ayak birbirinden ayrıldı; ayak uçları öne bakıyor, tabanlar zemine yakın oturuyor. Gövde oturur peluş siluetine göre yeniden oranlandı.
- Kollar kısaltılıp yuvarlatıldı; üç altın düğmeli koyu üniforma, açık yaka ve bel bandı ayrıştırıldı.
- Ön saç tek bir kütle olarak bırakılmadı: yedi ayrı perçem, iki yanda koyu kökten turkuaz/mint uca giden uzun tutamlar ve arka saç katmanları tanımlandı.
- Ekran görüntüsündeki gereğinden yüksek seçim kutusunu azaltmak için blok seçme/çarpışma şekli 1 blok yüksekliğinde tek bir kompakt şekle çekildi.
- Dünya modeli ve item/GUI renderer'ı ayrı kaldı; birinci/üçüncü şahıs, sağ/sol el ve GUI dönüşümleri korunuyor.

### 2. Hollow Purple — eski çizgi animasyonu yerine tek altı aşamalı renderer

- Eski `HollowPurpleRenderer.java` sınıfı kaldırıldı; tek görsel giriş noktası `HollowPurpleSixStageRenderer.java` oldu.
- Ana kök neden bulundu: sunucu `elapsedTicks` alanına zaten aşamaya göre sıfırlanmış süreyi gönderiyordu. İstemci `stageAgeTicks()` içinde bu değerden toplam timeline başlangıcını bir kez daha çıkarıyordu. Sonuç olarak Blue, Red, birleşme ve diğer aşama animasyonları sürekli sıfırıncı tick'te kalıyordu. İkinci çıkarım kaldırıldı.
- Erken duvar çarpışmasında darbe efekti gerçek çarpışma anında başlıyor; etki yaşı uçuş aşamasında da ilerliyor ve sonrasında artçı sahneye devam ediyor.
- Küre 8 katmanlı hacim geometrisi, 4 ayrı düzlemde dönen enerji halkası, içe kıvrılan filamanlar ve küçük yörünge enerji düğümleriyle yeniden işlendi.
- Uçuş izi 1.55 blokluk kısa bir uyandırma iziyle sınırlandı. Sürekli beam/laser geometri yolu bırakılmadı.
- `hollow_purple.fsh` basit çizik/noise görünümünden 4 oktavlı domain-warped plasma shader'a dönüştürüldü; fresnel, hacim bulutu ve enerji filamanları eklendi.
- Görsel kalite varsayılanı `2 / cinematic detail` yapıldı. Bu yüksek detay profilidir; gerçek donanım ray tracing'i veya RTX'e özel API kullanıldığı anlamına gelmez.
- 35 saniyelik süre, 66 blok menzil, 2.42 blok küre yarıçapı, varsayılan 2500 hasar, sunucu çarpışması ve terrain ayarı korundu.
- Türkçe/İngilizce yetenek açıklaması ve HUD metni artık ışından değil ilerleyen küreden söz ediyor.

## Otomatik kontroller

| Kontrol | Sonuç |
|---|---|
| Java 17 kaynak dili parser kontrolü | 48 Java dosyası, 0 sözdizimi hatası |
| Kaynak JSON dosyaları | 10/10 geçerli |
| PNG dokuları | 10/10 okunabilir |
| Peluş ve shader kaynak dosyaları | Zorunlu 7/7 mevcut |
| Eski fleece dosyası ve eski Hollow renderer sınıfı | Kaldırıldı |
| Eski beam/ışın UI açıklamaları | Kaynak dillerde kalmadı |
| Forge/Gradle build | Yapılmadı |
| Minecraft oyun içi render testi | Yapılmadı |

## Bilinen sınırlar

- Bu ortamda `gradle` veya `gradlew` bulunmuyor. Yüklü Java 21; hedef Forge 1.20.1/Java 17. Bu nedenle Forge derlemesi, JAR üretimi ve gerçek shader compile testi yapılamadı.
- Minecraft içinde peluş renkleri, oturuşu, el/GUI dönüşümleri ve Hollow Purple'ın altı animasyon aşaması doğrulanmadı.
- RTX 4070 seviyesine benzetmek için yüksek detaylı geometri ve prosedürel shader varsayılan yapıldı; gerçek ray tracing veya belirli FPS garantisi verilmez.

**Bu rapor kaynak kodu ve otomatik statik kontrolleri açıklar; oyun içinde başarı iddiası değildir.**
