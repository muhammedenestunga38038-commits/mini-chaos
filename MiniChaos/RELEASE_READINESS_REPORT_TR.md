# Mini Chaos — kapsamlı kaynak denetimi ve sürüm notları

## Sabit tutulan proje kimliği ve kapsam
- Minecraft Java 1.20.1, Forge 47.2.0, Java 17 hedefi korunur.
- Mod ID `mini_chaos` ve görünen ad `Mini Chaos` değiştirilmez.
- Seçilebilir yetenekler yalnızca Cosmic Atomic (eski dahili I AM ATOMIC ID'si), Hollow Purple ve Gate of Babylon'dur.
- Emekliye ayrılmış yetenekler geri eklenmemiştir. Chaos Orb, Cosmic Atomic sırasında kılıca dönüşüm ve Muichiro Plush dekorasyonu korunmuştur.

## Yetenek güncellemeleri
- Cosmic Atomic: 25 saniyelik sekans (10 sn yüklenme, 10 sn salım, 5 sn artçı enerji), 6.500 hasar, 90 sn cooldown. Eski dahili seçim kimliği ve başlatma akışı korunur.
- Hollow Purple: 35 saniyelik dört aşama, 60 blok ışın menzili, genişletilmiş hit hacmi ve hedef başına 2.500 hasar; 60 sn cooldown.
- Gate of Babylon: sekiz boyutsal altın portal ve dört salvo. Salvolar kılıç, mızrak, ok ve enerji mızrağı siluetlerini dönüşümlü kullanır. Tam dört salvo boyunca hedef başına toplam hasar 4.538; cooldown 120 sn.
- Cooldown bitişleri oyuncunun kalıcı verisinde saklanır.
- PvP kapalı sunucularda diğer oyuncular hedef alınmaz; takım arkadaşları ve yeteneği kullanan oyuncu da hedef dışıdır.
- Cosmic Atomic ve Hollow Purple için hasar / arazi kaldırma seçenekleri sunucu yapılandırmasında tutulur.

## Teknik notlar
- Hasar ve blok değişimleri sunucu otoritesinde kalır; dünya-uzay geometrisi ve kamera efektleri istemcide çizilir. Forge parçacık API'sinin client-only render ile ortak/senkronize referans ayrımı gözetilir.
- Gate mermi çarpışması fizik tabanlı entity değildir; sunucu, istemcideki 3D silahların paylaşılan yerleşim ve uzunluk değerleriyle uyumlu kısa segment kontrolleri yapar.
- Cosmic Atomic ve Hollow Purple arazi kaldırma işlemleri eşya düşürmez; blok varlıkları, kırılmaz / çok sert bloklar ve yüklenmemiş chunk'lar korunur.
- Gerçek FPS, server tick maliyeti, görsel kalite ve çok oyunculu kararlılık ayrıca oyun içinde test edilmelidir.

## Test sınırı
JSON / MCMeta kaynakları, statik referanslar ve ZIP bütünlüğü denetlenebilir. Bu çalışma ortamında Gradle bulunmadığından ForgeGradle derlemesi çalıştırılamadı. GitHub Actions Java 17 + Gradle 8.8 derlemesi ve Minecraft 1.20.1 tek oyunculu / ayrılmış sunucu testi son onay için gereklidir.
