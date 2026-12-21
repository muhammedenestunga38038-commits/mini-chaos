# Muichiro Peluş V2
- Yeni dörtgen ağ modeli (yaklaşık 16.500 dörtgen; eski: 166.880 üçgen), tek doku atlası + 3 yüz dokusu.
- Düzeltme: eski yükleyici üçgenleri QUADS tamponuna yazıyordu.
- Düzeltme: eşya görünümü blok küpünün köşesine göre kayıktı; duruşlar artık models/item/muichiro_plush.json içinde.
- Düzeltme: kırılma parçacığı dokusu textures/block altına taşındı.
- Yeniden üretmek için: python3 tools/generate_muichiro_plush.py (numpy, Pillow, scipy)
- Oyun içinde henüz test edilmedi; derleme de yapılmadı (Forge bağımlılıkları çevrimdışı yok).
