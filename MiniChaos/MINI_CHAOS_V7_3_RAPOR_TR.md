# Mini Chaos V7.3

## Hollow Purple çökmesi
Çökme günlüğü elimde yok; koddan bulunan en güçlü aday: atış kol pozu (ArmPose) oyuncu modeli çizildikten sonra ekleniyordu.
Java'nın switch tablosu bu durumda ArrayIndexOutOfBounds ile kapanır. Poz artık eşyalar kurulurken ekleniyor.
Ayrıca efekt hattındaki bir hata artık oyunu kapatmak yerine günlüğe yazılıp hattı devre dışı bırakıyor.
**Oyunda doğrulanmadı.** Yine çökerse crash-reports klasöründeki dosyayı gönderin.

## Performans (görüntü aynı kalacak şekilde; FPS ölçülmedi)
- Tüm ekranı gezen parçacık/yıldırım/enkaz döngüleri sınır testiyle atlanıyor.
- Kılıç tarlası yürüyüşü kılıç yüksekliğinin dışına çıkınca duruyor.
- 42 süs kılıcının geometrisi bir kez üretiliyor.
- Atomic ve Tengai krateri tick başına en çok 9 ms; render hedefleri 60 sn boşta kalınca bırakılıyor.

## Blade Works
5 salvo x 6 = 30 kılıç, toplam hasar aynı. Yalnızca görülebilen canlılar hedeflenir, kılıçlar sırayla dağıtılır;
ölen/saklanan hedefin fırlatılmamış kılıcı başkasına döner. Belirme, havada bekleme, hizalanma, ani fırlatma;
en çok ilk 8 tickte hafif düzeltme. Görünür hedef yoksa salvo atlanır. Çarpmada enerji patlaması; salvolar arasında sabit kamera.

## Tengai Shinsei
Yeni yetenek: 5 aşama (21,5 sn), 1200 hasar tek seferde, krater (ayarlanabilir, varsayılan 24), kendi shader'ı, kamerası, 5 sesi.

## V7.2'den eklenenler
4 logolu 2x2 menü; Doomy (500.000 HP, yumurtası yaratıcı sekmede; boş elle sağ tık sayacı sıfırlar, yaratıcıda Shift+sağ tık siler).

## Henüz yapılmadı
- Chaos Orb'un yeni 3D modeli.
- Gradle derlemesi ve oyun içi test (bu ortamda Forge yok).
