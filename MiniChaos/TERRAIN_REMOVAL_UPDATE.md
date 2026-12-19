# Cosmic Atomic — arazi yıkımı (güncel)

- Blok yıkım alanı: **100 blok yarıçap / 200 blok çap**.
- Yatay dairede merkezden 100 blok uzaklığa kadar 31.417 X/Z sütunu hesaplanır.
- Krater merkezinde en fazla 46 blok derinlik uygulanır; derinlik dış kenara doğru yumuşak biçimde azalır.
- Varlık etki yarıçapı ayrı olarak 48 bloktur. Varsayılan hasar 6.500'dür.
- Arazi işlemi sunucu tarafında, blok başına sınırlandırılmış paketler hâlinde yapılır. Yüklenmemiş chunk'lar zorla yüklenmez; doğal olarak yüklenmeleri için beş dakika boyunca yeniden denenir.
- Sunucu kapanırsa veya beş dakikalık bekleme penceresi biterse hâlâ yüklenmemiş chunk'lar değişmeden kalır.

Bu nedenle 100 blokluk hedef geometri doğru hesaplanır, ancak gerçek dünyada tam dairenin oluşması ilgili chunk'ların yüklenebilir olmasına bağlıdır.
