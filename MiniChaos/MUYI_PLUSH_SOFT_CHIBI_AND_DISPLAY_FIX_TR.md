# Muyi / Muichiro Peluş — Yumuşak Chibi ve Görünüm Revizyonu

## Uygulanan model iyileştirmeleri

- Yanak hacmi daha dolgun olacak şekilde kafa profilinin alt-orta bölgesi genişletildi; pembe yanak dokusu büyütülüp daha yumuşak bulanıklaştırıldı.
- Burun küçük, sıcak tonlu ve yumuşak bir nokta; ağız daha küçük ve ince nakış görünümünde düzenlendi.
- Turkuaz gözlerin parlaklığı artırıldı; ana ve ikincil ışık yansımaları büyütülerek daha sıcak/canlı ifade verildi.
- Kollar kısaltılıp daha tombul hale getirildi; manşet ve el bağlantıları yeni bilek konumuna taşındı.
- Oturan bacak ve botların öne uzanan profili kısaltıldı, ayak hacmi daha yuvarlak hale getirildi.
- Ön saç perçemleri daha dolgun ve yumuşak geçişli olacak şekilde yeniden üretildi. Ayrı saç parçaları ve turkuaz uç gradyanı korunmuştur.
- OBJ, MTL, düzenlenebilir Blockbench modeli ve yüz dokusu varyantları aynı model üretim betiğinden yeniden oluşturuldu.

## Elde ve dünyada duruş kontrolü

- Birinci/üçüncü şahıs sağ ve sol el için ayrı eşya dönüşümleri korunmuştur.
- GUI, sabit sergileme, yere düşmüş eşya ve kafa bağlamları için ayrı dönüşümler korunmuştur.
- Dünya modeli merkezde konumlanır ve dört yatay yöne `FACING` ile döner.
- Yeni OBJ sınırları yaklaşık X: -6.55..6.55, Y: 0.16..17.86, Z: -5.65..5.41 model birimidir. Dünya ölçeği 0.82 ile model yaklaşık 0.67 blok genişlikte, 0.91 blok yüksekliktedir; mevcut seçim/çarpışma hacmi bu silueti kapsar. Tabanın dünya zeminine gömülmemesi için alt sınır pozitif Y'de bırakılmıştır.

## Doğrulama sınırı

- Model üretim betiği başarıyla çalıştırıldı; 61 OBJ parçası ve 166.880 üçgen üretildi.
- OBJ/MTL/texture dosyaları aynı kaynak üretim akışından güncellendi.
- Minecraft Forge 1.20.1 içinde gerçek zamanlı el, GUI, yere düşme ve yerleştirilmiş blok ekran görüntüsü testi bu çalışma ortamında yapılamadı. Bu nedenle oyun içi görsel test tamamlandı iddiası yoktur; elde/dünya uyumu kaynak dönüşümleri ve model sınırları üzerinden kontrol edilmiştir.
- Mevcut mod kimliği, kayıt sistemi, yetenekler ve diğer özellikler değiştirilmedi.
