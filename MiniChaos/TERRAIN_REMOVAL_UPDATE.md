# Mini Chaos — arazi kaldırma ve sunucu kontrolü

## Cosmic Atomic
- 25 saniyelik sinematik süre ve 48 blokluk alan yarıçapı kullanılır. Uygun hedef başına hasar 6.500'dür.
- Arazi etkisi en fazla 80.000 aday konumu kontrol eder; tick başına en fazla 650 aday işlenir.

## Hollow Purple
- 60 blokluk ileri ışın koridoru ve genişletilmiş hit hacmi kullanılır. Uygun hedef başına hasar 2.500'dür.
- Arazi etkisi en fazla 12.000 aday konumu kontrol eder; tick başına en fazla 128 aday işlenir.

## Sunucu ayarları
- Arazi kaldırma iki yetenek için ayrı ayrı kapatılabilir.
- Hasar değerleri sunucu yapılandırmasından ayarlanabilir; varsayılanlar Cosmic Atomic 6.500, Hollow Purple 2.500 ve Gate of Babylon (dört salvo toplamı) 4.538'dir.

## Güvenlik ve performans sınırları
- Blok varlıkları, negatif sertlikteki / çok sert bloklar, yüklenmemiş chunk'lar ve dünya yüksekliği dışındaki konumlar atlanır.
- Bloklar ganimet üretmeden doğrudan havaya çevrilir; item entity yığını oluşturulmaz. Ağır geometri istemcide çizilir.
- ForgeGradle derlemesi ve oyun içi çok oyunculu / performans testi Java 17 + Gradle 8.8 ortamında yapılmalıdır.
