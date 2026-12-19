# Gate of Babylon — 32-portaalinen güncel uygulama

- Mevcut Mini Chaos sürümünde **32 altın portal** kullanılır.
- Portallar dört derinlik katmanına yayılır; yükseklik, yatay konum, açı, boyut ve açılma gecikmesi portal bazında değişir.
- Dört saldırı dalgasında sekizer silah çıkar: toplam 32 portalın her biri bir kez kullanılır.
- Silah sınıfları: kraliyet kılıcı, mızrak, ok ve boyutsal mızrak. Her sınıfın uzunluğu, genişliği ve görsel silueti ayrıdır.
- Her silah önce kendi portalının normal yönünü izleyerek çıkar, ardından hedef koridoruna kavisli bir geçiş yapar.
- İstemci görsel uçuşu ve sunucu çarpışması `GateProjectileLayout` ortak matematiğini kullanır. Gerçek isabet noktaları istemcilere bildirilir.

Bu belge mevcut 32 portal ayarını açıklar; önceki 150 kapılı tasarım notları tarihsel olarak geçerlidir ve artık güncel değildir.

Oyun içi test yapılmadığından, gerçek istemci görüntüsü ve çarpışmalar henüz onaylanmış değildir.
