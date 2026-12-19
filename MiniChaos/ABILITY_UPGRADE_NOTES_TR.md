# Mini Chaos — Yetenek Güncellemesi

Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`

## Cosmic Atomic
- Görünen ad Cosmic Atomic olarak değiştirildi; eski `I_AM_ATOMIC` dahili yetenek ID'si ve Chaos Orb başlatma akışı korundu.
- Süre 25 saniye: 10 sn şarj, 10 sn kozmik salım, 5 sn artçı enerji.
- Sunucu tarafındaki alan hasarı hedef başına 6.500 olarak ayarlandı. Mevcut 90 sn cooldown korundu.
- Kamera, oyuncu pozu, render aşamaları, ses metinleri ve HUD yeni süre/isimle eşleştirildi.

## Hollow Purple
- 35 saniyelik dört aşamalı sinematik korundu.
- Işın uzunluğu 60 blok; sunucu hit hacmi 7 blok yarı genişlik ve 5 blok yarı yükseklik.
- Işın hacmine giren uygun hedef başına hasar 2.500. Alan hasarı ve arazi düzenleme sunucu tarafında kalır; 3D ışın/şok halkaları istemcide çizilir.
- Kamera, 60 blokluk etki ucunu takip edecek şekilde güncellendi.

## Gate of Babylon
- Sekiz altın boyutsal kapı ve dört salvo korunur. Her salvo görsel olarak farklı cephane arketipleri döndürür: kılıç, mızrak, ok ve boyutsal enerji mızrağı.
- Her salvo için ayrı sunucu çarpışma kontrolü, aynı istemci silah düzeni ve geometri uzunluklarıyla eşleştirilir.
- 4.538 toplam hasar, dört salvo boyunca hedef başına paylaştırılır (tam dizi boyunca hedef her salvoya isabet ederse toplam 4.538).
- Cooldown 120 saniyeye çıkarıldı.

## Korunan sistemler ve test notu
- Üç seçilebilir yetenek yalnızca Cosmic Atomic (eski dahili ID), Hollow Purple ve Gate of Babylon'dur. Chaos Orb, seçim/ağ sistemi, Muichiro Plush blok ve tarifleri korunmuştur.
- Hasar, cooldown, sunucu tarafı hedef seçimi ve blok değişimleri istemci VFX'inden ayrı tutulur. Ağır geometri oluşturma istemcide yapılır; render iki en yakın aktif gösterimle sınırlandırılır.
- İstemci `ultimate_vfx_quality` ayarı: 0=düşük, 1=denge, 2=yüksek. Uzak efekt menzili, aynı anda işlenen efekt adedi ve Hollow Purple geometri yoğunluğunu düşürür; hasarı değiştirmez.
- Bu paket kaynak değişiklikleriyle hazırlanmıştır; ForgeGradle derlemesi ve oyun içi FPS/çok oyuncu testleri ayrıca çalıştırılmalıdır.
