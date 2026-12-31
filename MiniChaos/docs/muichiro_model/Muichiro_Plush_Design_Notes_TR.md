# Muichiro Tokito Kawaii Peluş — Modelleme Notları

- Model Blockbench 5.0 `free` formatında düzenlenebilir `.bbmodel` olarak kaydedildi.
- Minecraft runtime için aynı geometri UV/normal içeren OBJ/MTL olarak dışa aktarıldı.
- Kafa ve yüz tek sürekli mesh'tir. Ön yarımküre karakter yüz UV alanını, arka yarımküre temiz ten UV alanını kullanır; ayrı yüz paneli veya çene dikişi yoktur. Açık göz, göz kırpma ve gülümseme aynı kafa dokusunun varyantlarıdır.
- Ana kafa ve gövde Catmull-Rom profilli sürekli yüzeylerle oluşturulmuştur.
- Saç tacı, 9 farklı uzunluk/genişlikte yumuşak ön perçem, 6 yan tutam, 11 uca doğru incelen arka saç kilidi ve kafayı izleyen kavisli arka saç kabuğu ayrı gruplardır.
- Yumuşak el ve ayak silueti; kısa oturur poz, yakalık, üç altın düğme, kemer ve beş yapraklı tokalar bulunur.
- `.bbmodel` içinde `plush_idle_breath` animasyon döngüsü vardır; oyun runtime'ında da mevcut render döngüsü kullanılır.
- Eşya ve dünya render dönüşümleri `MuichiroPlushRenderer` içinde ayrı tutulur.
