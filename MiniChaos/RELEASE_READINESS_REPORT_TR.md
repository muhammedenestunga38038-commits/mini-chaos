# Mini Chaos — kapsamlı kaynak denetimi ve sürüm notları

## Sabit tutulan proje kimliği ve kapsam
- Minecraft Java 1.20.1, Forge 47.2.0, Java 17 hedefi korunur.
- Mod ID `mini_chaos` ve görünen ad `Mini Chaos` değiştirilmez.
- Seçilebilir yetenekler yalnızca I AM ATOMIC, Hollow Purple ve Gate of Babylon'dır.
- Daha önce emekliye ayrılmış yetenekler kaynak kodundan, kayıtlarından, dil girdilerinden, seslerinden ve model kaynaklarından çıkarılmıştır; yeniden etkinleştirilmemiştir.
- Chaos Orb, Atomic sırasında kılıca dönüşüm, mevcut üç ultimate ve Muichiro peluş dekorasyonu korunur.

## Yapılan kapsamlı düzeltmeler
- Yetenek seçimi sunucu tarafında doğrulanır; aynı oyuncuda iki ultimate'in eşzamanlı başlaması engellenir.
- Cooldown bitiş zamanları oyuncunun kalıcı NBT verisinde tutulur. Çıkış / giriş, ölüm sonrası oyuncu klonlaması ve boyut değişimleri cooldown'ı sıfırlamaz.
- Cooldown süreleri aktivasyon anında başlar: I AM ATOMIC 90 sn, Hollow Purple 60 sn, Gate of Babylon 45 sn. Sinematik animasyon süreleri cooldown süresinden bağımsızdır.
- I AM ATOMIC'in 44 saniyelik süresi değiştirilmemiştir: 18 sn hazırlık, 16 sn salım ve 10 sn enerji izi.
- I AM ATOMIC'in büyük arazi ofset listesi arka planda hazırlanır; ilk menü açılışında veya patlama tick'inde 100 bin konumun sıralanması yapılmaz.
- Hollow Purple kamera hareketi 48 blokluk ışın uzaması ve 52 tick gecikmeli darbe anıyla hizalanır.
- Gate of Babylon görsel mızrakları ve sunucu çarpışma kontrolü ortak portal / şerit / hız geometrisini kullanır.
- PvP kapalı sunucularda diğer oyuncular hedef alınmaz; takım arkadaşları ve yeteneği kullanan oyuncu da hedef dışıdır.
- I AM ATOMIC ve Hollow Purple hasarı ile arazi kaldırma davranışı sunucu yapılandırmasından ayarlanabilir. Varsayılanlar mevcut oyun tasarımını korur.
- Creative tab yalnızca Chaos Orb ve Muichiro Peluşu içerir.
- 15 JSON / MCMeta kaynağı, 3 model JSON, 16 PNG, 15 ses olayı / OGG referansı, 37 Java dosyasının proje içi importları ve blok / model / doku yönlendirmeleri statik olarak kontrol edilmiştir. 15 OGG dosyasının tümü FFmpeg ile çözümlenmiştir. Gate mızrak hareketinin saf Java yerleşim hesabı ayrıca derlenip monoton hareket testiyle doğrulanmıştır. CI iş akışı Java 17 ve Gradle 8.8 ile Forge derlemesi çalıştıracak şekilde ayarlanmıştır.

## Bilinen sınırlar
- Gate of Babylon mızrakları bağımsız fizik tabanlı mermi entity'leri değildir; sunucu tarafında görünür mızrak şeritleriyle eşleşen dar segment kontrolleridir. Tam blok görüş çizgisi / fizik tabanlı mermi simülasyonu sonraki geliştirme adımıdır.
- I AM ATOMIC ve Hollow Purple arazi kaldırma işlemleri eşya düşürmez; blok varlıkları, kırılmaz / çok sert bloklar ve yüklenmemiş chunk'lar korunur. Komşu blok güncellemeleri performans için atlanır; bu nedenle karmaşık redstone / sıvı düzeneklerinde yan etkiler oyun içinde ayrıca test edilmelidir.
- Animasyonlar, shader, oyuncu kamerası ve ses senkronizasyonu kaynak kodundan incelenebilir; gerçek FPS, sunucu tick maliyeti, görsel tutarlılık ve çok oyunculu davranış bu ortamda ölçülmemiştir.
- Arşivde Gradle wrapper yoktur. GitHub Actions iş akışı Java 17 ve Gradle 8.8'i kurarak derleme yapar; yerel derleme için aynı sürümler kurulmalıdır.

## Test durumu
Kaynak ve kaynak-varlık denetimleri başarılıdır. Ancak paket hâlâ kaynak doğrulama aşamasındadır. Bu çalışma ortamında Gradle ve Java 17 bulunmadığı (yalnızca Java 21 bulunduğu) için ForgeGradle derlemesi çalıştırılamamıştır. Bu nedenle bu pakete "derlendi", "oyunda test edildi" veya doğrulanmış "10/10" etiketi verilmez. Son onay için GitHub Actions derlemesi ve Minecraft 1.20.1 istemci / ayrılmış sunucu testi gereklidir.
