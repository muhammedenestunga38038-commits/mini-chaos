# Muichiro Plush — gerçek 3B OBJ yeniden yapımı

## Neden yöntem değiştirildi?

Önceki sürümlerde kafa/gövde/saç geometrileri Java renderer içinde elipsoid ve yuvarlatılmış primitive'lerle üretiliyordu. Bu yaklaşım, onaylanan kawaii peluş referansındaki tek parça görünümü ve saçın katmanlı siluetini doğru kurmayı zorlaştırıyordu. Bu güncellemede procedural mesh oluşturma kaldırıldı; bunun yerine gerçek, harici bir OBJ mesh ve UV dokuları eklendi.

## Yeni model varlıkları

- `models/entity/muichiro_plush.obj`: runtime pivotlu geometri.
- `models/entity/muichiro_plush_editable.obj`: Blender/Blockbench sahne düzenlemesi için pivotları vertex'lere işlenmiş dışa aktarım.
- `models/entity/muichiro_plush.mtl`: dokuz materyal tanımı.
- `textures/entity/muichiro_plush_*.png`: saç, ten, açık/kırpık/gülümseyen yüz, üniforma, turkuaz, altın ve bot dokuları.
- `docs/design_reference/MUICHIRO_PLUSH_OBJ_PREVIEW.png` ve `...THREEQUARTER_PREVIEW.png`: kaynak mesh'ten yazılımsal önizlemeler.

Mesh doğrulaması: 60 ayrı grup/pivot, 21.956 üçgen, 65.868 pozisyon/UV/normal kaydı. Tüm yüz indeksleri geçerli, UV koordinatları 0–1 aralığında ve normaller birim uzunluğa normalize edilmiştir. 9 materyalin MTL doku yolları çözümlenir ve dosyalar mevcuttur.

## Geometri ve görünüm

- Yuvarlatılmış chibi kafa ve kavisli yüz yüzeyi.
- Simetrik büyük turkuaz gözler, kaş/kirpik çizgileri, pembe yanaklar ve küçük ağız.
- Ayrı kafa pivotuna bağlı saç tacı.
- Yedi bağımsız ön perçem; köklerinden dönen altı yan ve dört arka saç kilidi.
- İki turkuaz çiçek tokası ve altın merkezleri.
- Kısa kollar, manşetler, altın düğmeli koyu üniforma, oturur bacaklar ve ayrı bot/sole parçaları.
- Hafif nefes, kafa hareketi, kol salınımı, saç hareketi, göz kırpma ve gülümseme döngüsü.

## Minecraft entegrasyonu

`MuichiroPlushModel` artık OBJ dosyasını ResourceManager üzerinden okuyan bir yükleyici/mesh renderer'dır; procedural `softShape`, elipsoid ve eski ModelLayerLocation yolu kullanılmaz. OBJ `o` grupları ve `# pivot` satırları animasyon parçalarına dönüştürülür. Mesh bir kere yüklenir ve render sırasında yeniden oluşturulmaz.

Dünya modeli ile eşya modeli aynı mesh'i kullanır, ancak dönüşüm değerleri ayrıdır: GUI, FIXED, GROUND, birinci şahıs sağ/sol el, üçüncü şahıs sağ/sol el ve HEAD bağlamları ayrı ayarlanmıştır. BlockEntity render sınırı ve blok şekli modelin dış ölçülerine göre ayarlanmıştır. Kırmızı hasar tonu oluşmaması için tüm mesh vertex'leri `OverlayTexture.NO_OVERLAY` ile gönderilir.

## Değişmeyen sistemler

SHA-256 karşılaştırmasında aşağıdaki temel oyun dosyaları kaynak tabanıyla aynı kaldı:

- `UnlimitedBladeWorksManager.java`
- `HollowPurpleManager.java`
- `AtomicManager.java`
- `AbilitySelectionManager.java`
- `MiniChaosConfig.java`
- `AbilityDamage.java`
- `AbilityTargeting.java`

Bu çalışma yalnızca Muichiro peluş modeli, renderer, blok sınırları ve ilgili kaynak/önizleme varlıklarına odaklanmıştır.

## Otomatik kontroller

- OBJ runtime ve editable dışa aktarımı okundu.
- 60 grup ve 21.956 üçgen doğrulandı.
- Tüm yüz konum/UV/normal indeksleri doğrulandı.
- UV aralığı 0–1; normal uzunlukları yaklaşık 1.0.
- MTL içindeki 9 texture yolu çözümlendi.
- 10 Muichiro PNG dokusu açılıp doğrulandı (512×512 veya 256×256 RGBA).
- `models/block/muichiro_plush.json` particle dokusu mevcut üniforma dokusuna bağlı.
- Eski `muichiro_plush_fleece.png` ve eski ModelLayer referansları kaynaklardan kaldırıldı.
- Değişen 7 Java dosyasına Java 17 `javac --release 17` parser taraması uygulandı. Minecraft/Forge bağımlılıkları classpath'te olmadığından 206 sembol/paket çözümleme hatası alındı; ancak `';' expected`, `illegal start`, `reached end of file` gibi sözdizimi tanıları sıfırdı. Bu tam derleme değildir.

## Yapılmayan testler ve sınırlar

- Forge 1.20.1 / Java 17 tam Gradle derlemesi yapılmadı. Ortamda Java 21 var; Gradle ve Gradle Wrapper yok; dağıtım sunucusuna ağ bağlantısı da kurulamadı.
- Minecraft içinde dünya, GUI, birinci/üçüncü şahıs elde tutma ve sol el görünümü test edilmedi.
- Gerçek GPU ışıklandırması, yüzey normalleri ve doku filtreleme Minecraft içinde doğrulanmadı.
- Bu nedenle JAR üretilmedi; oyun içinde çalıştığı veya kusursuz olduğu iddia edilmiyor.
