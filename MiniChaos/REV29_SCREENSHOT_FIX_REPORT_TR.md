# Mini Chaos — Rev29 Ekran Görüntüsü Düzeltmeleri

**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`

Bu paket Rev30 değildir. Kullanıcının son ekran görüntüsünde görülen Hollow Purple hareket/kamera problemi, peluşun çok parçalı seçim kutuları ve karanlık yüzey görünümü ile UBW kılıç sayısı/hedefleme/portal istekleri için Rev29 kaynakları güncellenmiştir.

## 1. Unlimited Blade Works

- Saldırı düzeni **5 dalga × 5 kılıç = 25 saldırı kılıcı** olarak artırıldı.
- 42 dekoratif kılıç korunur. Her saldırı kaynağı, dekoratif kılıç indeksinden seçilir; 25 kaynak indeksinin tamamı birbirinden farklıdır.
- Kaynak indeksleri `(globalIndex * 17 + 3) mod 42` düzeniyle seçilir.
- Her saldırı kaynağında altın renkli, hacimli 3B portal açılır; kaynak dekoratif kılıç fırlatma sırasında kısa süreliğine solar.
- Dalga başlangıçları yeteneğin aktivasyonundan sonra tick 124, 202, 280, 358 ve 436'dır. Her dalgadaki beş kılıç 4 tick (yaklaşık 0,2 saniye) aralıkla fırlatılır; dalgalar yaklaşık 3,9 saniye aralıklıdır.
- Hız 2,55 blok/tick'ten 1,22 blok/tick temel değere düşürüldü (varyasyonla yaklaşık 1,15–1,32 blok/tick). Uçuş ömrü ve istemci görsel zamanlaması buna göre uzatıldı.
- Hedef seçimi önce geçerli düşman mobları / PvP kuralları izin veriyorsa oyuncuları tercih eder. Mermi, hedefin tahmini konumuna yönelir; hedef geçersizleşirse yakındaki uygun hedefi yeniden arar.
- Swept AABB ve bıçak boyunca örneklenmiş çarpışma, ayrı blok ışın kontrolleriyle korunur. Bir kılıç yalnızca ilk başarılı çarpışmasında hasar verir.
- Toplam ham hasar bütçesi korunur: **25 × 74,0 = 1850,0**. Hasar yalnızca gerçek sunucu isabetinde uygulanır. Hedefler arasında bölüşülür; kaçıran kılıç hasar vermez.

## 2. Hollow Purple

- Mermi hareketinin kendisi sunucuda ilerlemeye devam eder; sorun, sinematik kameranın küreyi sürekli ekran merkezinde tutmasıydı.
- Mermi aşamasındaki kamera artık sabit bir yan raydan uçuş koridorunun orta noktasına bakar. Böylece kürenin ekranda yol alması görünür olur.
- Mevcut 3B küre, kısa enerji izi, sunucu konumu, çarpışma ve durma mesafesi eşlemesi korunur. Eski devasa ışın görünümüne geri dönülmedi.
- Bu kamera davranışı Minecraft içinde henüz doğrulanmadı.

## 3. Muichiro Plush

- Birleşik beş parçalı VoxelShape kaldırılarak tek, tutarlı seçim/çarpışma silueti kullanıldı; blok seçilirken üst üste binen kutu çizgilerinin kaynağı olan çok parçalı şekil kaldırılmıştır.
- Şekil yüksekliği 1,36 blok, render culling sınırı 1,40 blok olarak ayarlandı; böylece taç ve saç üst kısmı render sınırında kesilmemelidir.
- Koyu saç ve üniforma tonları mağara ışığında tamamen siyaha gömülmemesi için açıldı.
- Yüz decal dokuları (açık göz, göz kırpma, gülümseme) ve yumuşak fleece dokusu korunup doğrulandı; fleece dokusu ince kumaş örgüsüyle yenilendi.
- Dünya görünümü ve item/GUI görünümü ayrı renderer dönüşümleri kullanmaya devam eder.
- Eski yerleştirilmiş blokların FACING blockstate'i dünyada saklanır. Ön yüz yanlış yöne bakıyorsa bloğu bir kez kırıp istenen ön yönden yeniden yerleştirmek gerekir.
- Tek kutu hâlinde kalan seçim çerçevesi hâlâ görülebilir; bu normal blok hedefleme sınırıdır. Birden fazla ince debug kutusu görünürse F3+B ile entity hitbox debug çizimlerinin açık olup olmadığı kontrol edilmelidir.

## Kontroller

| Kontrol | Sonuç |
|---|---|
| Java kaynak dosyalarının Java 17 dil seviyesi parser kontrolü | 48 dosya, 0 sözdizimi hatası |
| JSON kaynakları | 10/10 geçerli |
| PNG kaynakları | 27/27 okunabilir |
| Peluş renderer'ın doğrudan kullandığı doku yolları | Eksik yol yok |
| UBW atış hesabı | 25 kılıç, 25 farklı dekoratif kaynak, toplam 1850,0 ham hasar |
| ZIP bütünlüğü | Paketleme sonrası `unzip -t` ile kontrol edilecek |
| Forge Gradle derlemesi | Yapılamadı; sistemde Gradle ve Gradle Wrapper yok, yüklü Java 21.0.12.1; Java 17 Forge derleme araç zinciri mevcut değil |
| Minecraft oyun içi testi | Yapılmadı |

## Oyun içinde kontrol edilecekler

1. Hollow Purple sırasında kürenin sabit yandan kamera önünde gerçekten ilerlediği ve duvarda doğru yerde durduğu.
2. UBW'de beş dalganın her birinde beş ayrı altın portalın göründüğü, kılıçların portaldan çıktığı ve düşman moblara yönelerek çarptığı.
3. Tek mob tüm 25 kılıcı alırsa ham hasar toplamının 1850 olduğu (zırh/direnç gerçek can kaybını azaltabilir).
4. Peluş yüzünün yerleştirildiği yönden görünmesi, tek seçim kutusu, envanter/GUI ve iki elde yüzün kesilmemesi.

**Teslim notu:** Bu paket tam kaynak projedir. Forge derlemesi yapılmadığı için kurulabilir JAR üretilmemiştir. Parser kontrolü tam derlemenin yerine geçmez; oyun içi görsel/oynanış sonuçları doğrulanmış gibi sunulmamaktadır.
