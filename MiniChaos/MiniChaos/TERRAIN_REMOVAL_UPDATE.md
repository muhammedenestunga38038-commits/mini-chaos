# Mini Chaos — arazi kaldırma ve sunucu kontrolü

## I AM ATOMIC
- 44 saniyelik sinematik süre, 48 blok hasar yarıçapı ve 100 HP temel hasar korunur.
- Arazi etkisi en fazla 80.000 aday konumu kontrol eder; tick başına en fazla 650 aday işlenir.

## Hollow Purple
- 48 blokluk ileri ışın koridoru korunur.
- Arazi etkisi en fazla 12.000 aday konumu kontrol eder; tick başına en fazla 128 aday işlenir.

## Sunucu ayarları
- Arazi kaldırma iki yetenek için ayrı ayrı kapatılabilir. Varsayılan ayar açıktır; böylece mevcut oyun tasarımı korunur.
- Temel hasar değerleri sunucu yapılandırmasından ayarlanabilir.

## Güvenlik sınırları
- Blok varlıkları, negatif sertlikteki / çok sert bloklar, yüklenmemiş chunk'lar ve dünya yüksekliği dışındaki konumlar atlanır.
- Bloklar ganimet üretmeden doğrudan havaya çevrilir; item entity yığını oluşturulmaz.
- İki sistemde de sunucu otoritesi korunur.

## Doğrulama
Kaynak kodu ve JSON kaynakları statik olarak kontrol edilir. ForgeGradle derlemesi ve oyun içi çok oyunculu / performans testi Java 17 + Gradle 8.8 ortamında yapılmalıdır.
