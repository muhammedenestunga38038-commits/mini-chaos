# Mini Chaos — Hasar ve Performans Güncellemesi (Rev. 23)

Hedef: Minecraft Forge 1.20.1, Java 17. Bu notlar kaynak koduna uygulanan değişiklikleri ve doğrulama sınırlarını açıklar.

## Hasar davranışı

- `AbilityDamage` ortak sunucu tarafı hasar yardımcısı kullanılır. Hedefin kısa vanilla hasar bağışıklığı penceresi sıfırlanır; takım, sahip, canlılık ve sunucu PvP kuralları korunur.
- Unlimited Blade Works artık yalnızca çevre gösterimi değildir: alan süresince 176, 276, 376 ve 476. tiklerde dört gerçek sunucu tarafı rezonans darbesi uygular. Her darbe varsayılan 24 hasar verir ve varsayılan 32 blok yarıçapında, oyuncunun o anki konumu etrafında hedef arar. Hasar ve yarıçap sunucu ayarlarından değiştirilebilir.
- Hollow Purple, tanımlı 66 blokluk ışın koridorunda bir hedefe aktivasyon başına bir kez, varsayılan 2500 hasar uygular.
- Cosmic Atomic, 48 blokluk varlık etki alanında varsayılan 6500 hasar uygular.

## Cosmic Atomic arazi temizliği

- Yatay etki yarıçapı 100 bloktur; merkezde en fazla 46 blok derinliğe inen kademeli krater profili korunur.
- Bu profilin içinde kalan tüm hava olmayan bloklar temizlenir. Sertlik ve block entity filtresi yoktur; rastgele blok atlama maskesi yoktur. Blok düşürme/loot üretilmez.
- 100 blokluk diskte 31.417 sütun vardır. Kullanılan profil toplam yaklaşık 365.606 blokluk temizleme hacmi oluşturur.
- İşlem sunucu tikine bölünmüştür: Cosmic Atomic iş kuyruğunun toplam bütçesi 256 konum/tik. Bu, bir anda büyük takılmayı önler; bütün krater aynı anda oluşmaz.
- Yüklenmemiş chunk'lar zorla yüklenmez; doğal olarak yüklenirlerse en fazla 5 dakika yeniden denenir. Dünya sınırı ve dünya yüksekliği kuralları korunur.

## Hollow Purple arazi temizliği

- Işın koridorunun 28.611 benzersiz yerel konumu önceden hesaplanır.
- Koridor içinde hava olmayan her blok temizlenir; sertlik, block entity veya rastgele olasılık nedeniyle blok bırakılmaz. Düşen eşya oluşturulmaz.
- Temizleme işi sinematik sona erdikten sonra da bağımsız sunucu iş kuyruğunda sürer.
- Hollow Purple iş kuyruğunun toplam bütçesi 256 konum/tik. Yüklenmemiş chunk'lar zorla yüklenmez, 5 dakika boyunca yeniden denenir.

## FPS / render optimizasyonu

- `ultimate_vfx_quality` istemci ayarı eklendi: `0 = performance`, `1 = balanced` (varsayılan), `2 = cinematic detail`.
- Cosmic Atomic, Hollow Purple ve Unlimited Blade Works çizicilerinde uzaklık sınırı, aynı anda çizilen efekt sınırı ve geometri ayrıntısı kalite ayarına bağlandı.
- Atomic ve Hollow Purple shader'larındaki FBM gürültü katmanları azaltıldı.
- Unlimited Blade Works arazi yüksekliği sorguları her render karesinde yapılmak yerine istemci tiklerine dağıtılıp önbelleğe alınır.
- Muyi/Muichiro Plush çizicisindeki beş eğri yüzey daha önce her karede 128x96 ızgara kullanıyordu. Bu, tek plush için yaklaşık 245.760 yüzey verteksi üretiyordu. Yeni çizici kalite ve kamera uzaklığına göre LOD kullanır, 72 bloktan uzakta çizimi atlar, yakın dengeli seviyede 42x32 ızgaraya iner ve küre trigonometrik örneklerini önbelleğe alır. Bu, plush kaynaklı CPU ve GC yükünü ciddi biçimde azaltmayı hedefler.

## Önemli sınırlar

- Cosmic Atomic'in 100 blok yarıçapı tüm dikey dünyayı silmek anlamına gelmez; mevcut 46 blok derinlikli krater profili içindeki bloklar temizlenir. Bu, önceki alan/derinlik tasarımını korur.
- Yüklenmemiş chunk'lar zorla yüklenmediğinden, hiç yüklenmeyen chunk'taki bloklar o anda silinmez. Chunk sonradan yüklenirse 5 dakikalık yeniden deneme penceresinde işlenir.
- Gerçek ForgeGradle derlemesi ve oyun içi FPS/hasar testi bu çalışma ortamında yapılamadı. Statik JSON, kaynak kalıntısı ve Java sözdizimi taramaları yapıldı; bunlar Forge derlemesinin yerine geçmez.
