# Muichiro Tokito Peluş — Gerçek Model Yeniden Yapımı

## Kapsam

Bu teslim yalnızca Muichiro peluş modelini ve onun dünya/eşya render bağlantılarını yeniler. Diğer Mini Chaos yetenekleri, hasar yöneticileri, cooldown değerleri ve ağ sistemleri bu çalışma kapsamında değiştirilmedi.

## Model değişiklikleri

- Eski Java içi elipsoid/primitive karakter çizimi runtime yolundan kaldırıldı; runtime artık `models/entity/muichiro_plush.obj` dosyasını yükler.
- Düzenlenebilir Blockbench 5.0 `free` model dosyası `muichiro_plush.bbmodel` olarak üretildi.
- OBJ/MTL ve Blockbench modeli aynı 61 ayrı model grubunu kullanır.
- Son model sayıları: 61 grup, 84.961 vertex, 84.961 UV, 84.961 normal ve 166.880 üçgen.
- Kafa tek sürekli mesh'tir. Ön yarımküre yüz UV alanını, arka yarımküre sade ten UV alanını kullanır. Ayrı yüz paneli ve çene decal sınırı yoktur.
- Kafa alt profili yuvarlatıldı; ön/yan/arka saç silueti yeniden düzenlendi.
- Saç: 9 yumuşak ön perçem, 6 yan kilit, 11 uca doğru incelen arka kilit ve kavisli arka saç kabuğu.
- Yüz dokuları: açık göz, göz kırpma ve gülümseme.
- Üniforma, altın düğmeler, kemer, turkuaz manşetler, çiçek tokaları, eller ve oturur ayaklar ayrı malzeme/grup olarak bulunur.
- Dünya, GUI, yerde eşya, birinci şahıs ve üçüncü şahıs eşya dönüşümleri ayrı tutulur.
- Dünya yerleşim yüksekliği, modelin minimum Y koordinatı ve render ölçeğiyle eşleştirildi.

## Kaynak dosyalar

- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush.obj` — oyun runtime mesh'i
- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush.mtl` — materyal/doku bağlantıları
- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush.bbmodel` — düzenlenebilir Blockbench sahnesi
- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush_editable.obj` — düzenlenebilir OBJ dışa aktarımı
- `tools/rebuild_muichiro_plush_model.py` — geometri/doku/model üretim aracı
- `tools/render_muichiro_vtk_textured.py` — OBJ/MTL tabanlı çok açılı önizleme aracı
- `docs/muichiro_model/` — ön, üç-çeyrek, yan ve arka render önizlemeleri

## Yapılan otomatik kontroller

- OBJ yüzlerinin tamamı üçgen ve vertex/UV/normal indeksleri geçerli.
- Tüm UV koordinatları 0–1 aralığında.
- Tüm normal vektörleri birim uzunlukta tolerans içinde.
- MTL içindeki bütün doku yolları mevcut.
- Blockbench JSON dosyası parse ediliyor; 61 mesh element, 62 grup ve 1 idle animasyon döngüsü içeriyor.
- 10 aktif PNG materyal dokusu okunabiliyor.
- Eski `face_decal` grubu ve runtime Java'daki eski procedural elipsoid çizim yolu bulunmuyor.
- Dört açılı önizleme doğrudan son OBJ/MTL ve PNG dokularından VTK ile üretildi. Bunlar Minecraft ekran görüntüsü değildir.

## Doğrulanmamışlar

- Forge 1.20.1 derlemesi yapılmadı. Bu çalışma ortamında Gradle/Gradle Wrapper yok; yüklü JDK 21 ve hedef Java 17.
- Minecraft içinde dünya, envanter, birinci/üçüncü şahıs el render'ı ve animasyon test edilmedi.
- Blockbench uygulamasında `.bbmodel` dosyasının açılıp kaydedilmesi ayrıca doğrulanmadı.
- Gerçek oyun ışığında malzeme/renk görünümü ve FPS ölçülmedi.

Bu nedenle bu teslim bir kaynak/model yeniden yapımıdır; derlenmiş veya oyun içinde test edilmiş nihai JAR değildir.
