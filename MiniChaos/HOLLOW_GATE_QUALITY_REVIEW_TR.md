# Mini Chaos — Hollow Purple ve Gate of Babylon kalite incelemesi

## Hollow Purple
- 35 saniyelik dört aşamalı sinematik akış korunur.
- Katmanlı 3D ışın, hareketli sıkıştırma halkası, örgülü enerji lifleri ve çarpışma halkaları bulunur.
- Işın 48 blok menzile büyür; sunucu hasarı 52 tick gecikmeyle uygular.
- Yedi ayrı özgün ses olayı kullanılır.
- Arazi kaldırma varsayılan olarak açıktır; sunucu yapılandırmasından kapatılabilir. Blok varlıkları, çok sert bloklar ve yüklenmemiş chunk'lar korunur.

## Gate of Babylon
- Sekiz altın portal, dört salvo ve her salvola eşleşen sekiz dar saldırı hattı bulunur.
- Hasar sunucuda uygulanır; hedef bir salvo içinde bir kez vurulur.
- Açılış, salvo ve kapanış için üç özgün ses olayı vardır.
- Mızrak görselleri özel hafif 3D geometridir; bağımsız yüksek detaylı silah modelleri veya fiziksel mermi varlıkları değildir.

## Genel teknik düzeltmeler
- Yalnızca I AM ATOMIC, Hollow Purple ve Gate of Babylon seçilebilir.
- Başka bir yetenek çalışırken yeni bir yetenek seçilemez veya başlatılamaz. Aktif yeteneklerden birine ait saldırı durumu aynı oyuncuda diğer iki efektle çakışmaz.
- Cooldown verileri oyuncunun kalıcı verisine yazılır; çıkış / giriş ve ölüm sonrası oyuncu klonlamasında korunur. Sunucu PvP ayarı kapalıysa diğer oyuncular hedef olarak alınmaz.
- Sunucu yapılandırmasında I AM ATOMIC ve Hollow Purple hasarı ile arazi kaldırma seçenekleri vardır.

## Test sınırı
JSON, ses kayıt bağlantıları ve arşiv bütünlüğü statik olarak doğrulanabilir. Java 17 + Gradle 8.8 ile Forge derlemesi, oyun içi görsel test, çok oyunculu senkronizasyon ve FPS / server tick ölçümü ayrıca yapılmalıdır.
