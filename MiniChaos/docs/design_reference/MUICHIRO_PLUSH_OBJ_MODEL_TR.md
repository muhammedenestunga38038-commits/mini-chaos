# Muichiro Plush — gerçek OBJ model kaynağı

Bu peluş, eski Java elipsoid/superellipsoid çizim yaklaşımı kullanılmadan gerçek UV haritalı Wavefront OBJ mesh olarak hazırlanmıştır.

## Model dosyaları

- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush.obj` — oyunda kullanılan runtime mesh. Her `o` grubu ayrı bir animasyon parçasıdır; `# pivot` satırı o parçanın model koordinatlarındaki pivotunu tanımlar. Geometri pivot merkezine göre yereldir.
- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush_editable.obj` — pivotları vertex konumlarına işlenmiş sahne dışa aktarımı. Blender/Blockbench OBJ içe aktarma için kullanılır.
- `src/main/resources/assets/mini_chaos/models/entity/muichiro_plush.mtl` — dokuz materyalin haritası.
- `src/main/resources/assets/mini_chaos/textures/entity/muichiro_plush_*.png` — yüz, saç, ten, üniforma, turkuaz detay, altın ve bot dokuları.

## Model yapısı

Mesh 60 ayrı OBJ grubundan ve 21.956 üçgenden oluşur. Baş, yüz yüzeyi, kulaklar, saç tacı, yedi ön perçem, altı yan tutam, dört arka tutam, iki çiçek tokası grubu, gövde, yaka, kollar, eller, pelvis, oturur bacaklar ve botlar ayrı parçalardır. Yüz, başın yuvarlatılmış yüzeyine uyan kavisli bir mesh'tir; düz billboard değildir.

Tüm OBJ normalleri normalize edilmiştir. UV koordinatları 0–1 aralığındadır. Her malzeme adı runtime Java doku tablosuna bağlanır; MTL dosyası da harici model düzenleyicilerinde kullanılabilir.

## Minecraft entegrasyonu

`MuichiroPlushModel` OBJ kaynağını Minecraft ResourceManager üzerinden bir kez okur; vertex, UV, normal, material ve pivot bilgilerini mesh parçalarına ayırır. Model karesinde yeni geometri oluşturulmaz. `MuichiroPlushRenderer` dünya görünümünü, `MuichiroPlushItemRenderer` ise aynı mesh'in GUI, sabit sergileme, yerde eşya, birinci şahıs sağ/sol el ve üçüncü şahıs sağ/sol el dönüşümlerini ayrı uygular.

Modelin ölçeklenmiş tahmini boyutu yaklaşık 0,78 × 1,13 × 0,57 bloktur. BlockEntity render AABB ve seçim/çarpışma şekli bu dış sınırları kapsar. Render zemini, taban geometrisinin en altına yakın konumlandırılmıştır.

## Blender / Blockbench'e aktarma

Blender'da **File → Import → Wavefront (.obj)** ile `muichiro_plush_editable.obj` dosyasını açın. OBJ ile aynı klasörde `muichiro_plush.mtl` bulunmalıdır. Materyal dokuları otomatik çözülmezse `src/main/resources/assets/mini_chaos/textures/entity/` altındaki PNG dosyalarını ilgili materyallere bağlayın.

`muichiro_plush_editable.obj` sahne konumlarını vertex'lere işler ve statik düzenleme içindir. Oyun runtime dosyasının yerine doğrudan kopyalanmamalıdır. Runtime dosyasındaki obje/grup adları ve `# pivot` metaverisi animasyon iskeletinin parçasıdır.

## Önizlemeler

- `MUICHIRO_PLUSH_OBJ_PREVIEW.png` — OBJ ve dokulardan oluşturulmuş önden yazılımsal raster önizleme.
- `MUICHIRO_PLUSH_OBJ_THREEQUARTER_PREVIEW.png` — aynı mesh'in 32 derece döndürülmüş üç-çeyrek önizlemesi.

Bunlar Minecraft ekran görüntüsü veya gerçek GPU render'ı değildir; model geometrisi ve UV dokularının kaynak önizlemeleridir.
