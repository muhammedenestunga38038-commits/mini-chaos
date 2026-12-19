# Mini Chaos — Güncel Hazırlık ve Doğrulama Raporu

**Hedef:** Minecraft Forge 1.20.1 · Forge 47.2.0 · Java 17  
**Mod ID:** `mini_chaos`

## Seçilebilir ultimate yuvaları
- Cosmic Atomic
- Hollow Purple
- Unlimited Blade Works — Reality Marble (eski Gate of Babylon yuvasının yerine)

## Unlimited Blade Works uygulama özeti
- Süre 600 tick / 30 saniye; açılış 116 tick, kapanış 80 tick'lik yumuşak zaman aralıklarıyla yönetilir.
- Sunucu yöneticisi yalnızca başlangıç, süre, boyut değişimi, ölüm, çıkış ve iptali yönetir. Oyuncu konumu veya rotasyonu sabitlenmez.
- İstemcide ayrı skybox aşamasında kızıl-turuncu atmosfer yarımküresi, gerçek sis rengi geçişi; dünya çizim aşamasında zemin mühürü, 42 farklı 3D kılıç heykeli (elmas kesitli metal bıçak, balçak, kabza, sargı ve pommel), 4 hacimli dönen dişli, yüzen kristal kalıntılar ve oyuncunun hareketine tepki veren enerji halkası çizilir.
- Dört sabit rezonans sütunu oyuncu yaklaştığında daha parlak görünür; her sütuna ilk yaklaşmada tek seferlik metalik rezonans sesi tetiklenir. Etkileşim yalnızca çevresel geri bildirimdir, dünyayı veya canlıları değiştirmez.
- 4 özgün, prosedürel sentez ses dosyası kaydedildi ve farklı aşamalarda tetiklenir.
- Zemine, yalnızca istemcide ve yalnızca zaten yüklenmiş chunk yükseklik haritasını örnekleyerek çizilen koyu kızıl yarı saydam bir savaş alanı katmanı eklendi. Plaka dikişleri ve yüzey çatlakları görsel katmandır; gerçek bloklar değiştirilmez. Yükseklik örneklemesi her istemci tick’inde sınırlı sayıda yapılarak tek karede uzun tarama engellenir.
- Aktivasyonu kullanan oyuncu için yumuşak geçişli üçüncü şahıs kamera rayı eklendi. Kamera oyuncunun güncel konumunu takip eder; efekt bitince, oyuncu ölünce, boyut değişince veya bağlantı kesilince önceki kamera hedefi ve görünüm tipi geri yüklenir. Diğer oyuncuların kamerası değiştirilmez.
- Yeteneğin hasarı, hedef kilidi, çarpışması, fırlatılan nesnesi, blok düzenlemesi veya ayrı dimension kaydı yoktur. Dişliler derinlikli küboid parçalar ve katmanlı halkalarla çizilir; kılıç heykelleri yedi biçim ailesiyle genişlik, eğim, balçak ve kabza varyasyonları alır.

## Gate of Babylon temizliği
Eski manager, portal/atış yerleşimi, çarpışma bildirimi, istemci VFX, kamera, ağ paketleri, 4538 hasar ayarı, çeviri anahtarları ve ses varlıkları kaynak ağacından kaldırıldı. Eski yetenek ID 2 yeni Reality Marble sistemine yönlendirilir; selector'daki mevcut 3 slot sayısı değiştirilmedi.

## Korunan sistemler
Cosmic Atomic, Hollow Purple, Chaos Orb, Muichiro Plush kayıtları, mevcut tarifler ve Mod ID değiştirilmedi. Gate of Babylon dışındaki iki ultimate için mevcut hasar ve arazi ayarları bu çalışma kapsamında değiştirilmedi.

## Doğrulama durumu
- ZIP kaynak arşivinin ilk açılış bütünlük kontrolü başarılıydı.
- Bu revizyonda tüm 44 Java dosyası Java 17 dil seviyesiyle parser aşamasından geçti; sözdizimi hatası bulunmadı. Bu işlem Forge/Minecraft API tür kontrolü veya derleme yerine geçmez.
- 10 JSON dosyasının tamamı ayrıştırıldı; `sounds.json` içindeki 19 kayıtlı sesin OGG dosyası ve TR/EN altyazı anahtarı karşılığı doğrulandı.
- Yeni `sounds.json` ve TR/EN dil JSON'ları ayrıştırma kontrolünden geçti.
- Dört OGG dosyasının codec/kapsayıcı ve yaklaşık süreleri ffprobe ile kontrol edildi.
- Gate of Babylon'a ait Java kaynakları, ses varlıkları ve resource anahtarları kaldırıldı.
- **ForgeGradle derlemesi bu çalışma ortamında çalıştırılamadı:** Gradle 8.8, Gradle Wrapper ve yerel ForgeGradle önbelleği bulunmuyor; ağ/DNS erişimi olmadığı için dağıtım da indirilemedi. Tam derleme başarısı doğrulanmadı.
- **Minecraft istemcisinde test, gerçek GPU render testi, çok oyunculu görünürlük ve FPS ölçümü yapılmadı.** Bu yüzden derleme veya oyun içi başarı iddia edilmez.

## Önemli kaynak kapsamı notu
Bu arşivin `AbilitySelectionManager`, istemci seçici ve cooldown paketi üç ultimate yuvası tanımlar. İstenen toplam 10 seçilebilir yetenek bu kaynak sürümünde görünmüyor; boş sahte slotlar eklenmedi. Yalnızca mevcut üçüncü yuva değiştirildi.

Reality Marble, var olan Minecraft dimension'ının üzerinde çizilen senkronize bir client-rendered sahnedir; gerçek ayrı dimension değildir. Yeni savaş alanı görünümü, yalnızca yüklü chunk'lardaki heightmap örneklerine uyan yarı saydam bir zemin katmanı ile oluşturulur; bloklar kalıcı olarak değiştirilmez. Sınırlı örnekleme bütçesi taramayı birkaç tick'e yayar. Sahne özel PBR materyal/texture paketi veya ayrı shader pipeline kullanmaz; 3D geometri renkli yüzeyler ve yüzey başına tonlama üzerinden üretilir. Kamera rayı oyuncunun perspektifini geçici olarak üçüncü şahsa alır; yumuşak interpolasyonla konum/rotasyonu takip eder ve bitişte ilk kamera varlığını ve perspektif tipini geri yükler. Bu nedenle oyun içi kamera çarpışma ve farklı ekran oranları testi hâlâ gereklidir. RTX 4070 sınıfı hedef cihazda performans/kalite doğrulaması oyun içinde yapılmalıdır. Bu nedenle kaynak incelemesine dayanarak “9/10” veya animeyle birebir görsel eşdeğerlik iddiası yapılmaz.
