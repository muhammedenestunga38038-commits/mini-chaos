# Muyichiro Peluş Model Revizyon Raporu

## Bu revizyonda yapılanlar

- Önceki OBJ geometrisi değiştirildi; yeni oturan chibi silueti oluşturuldu.
- Kafa tek, yumuşak elipsoid hacim olarak yeniden kuruldu. Karemsi yüz paneli kaldırıldı; yüz işaretleri şeffaf dokulu, kafanın eğrisini takip eden bir yüzeyde.
- Saç kubbesi, yedi ayrı ön perçem, ayrı yan ve arka tutamlar, turkuaz uç gradyanı ve çiçek tokaları ayrı OBJ grupları olarak üretildi.
- Gövde, kollar, eller, oturan bacaklar, botlar, tabanlar, dikiş çizgileri, kemer ve düğmeler yeniden üretildi.
- Göz kırpma ve gülümseme için şeffaf yüz dokuları güncellendi.
- Açık renk üniforma yakası için ayrı materyal/doku eklendi.
- Modelin dünya Y koordinat aralığı 0.12–17.53 model birimi. Ayaklar artık orijin düzleminin altında değil.
- OBJ parça dönüşleri pivot çevresinde uygulanacak şekilde Java pose kodu düzeltildi: pivot noktasına taşı, döndür, ters taşı. Önceki kod pivotu iki kez ekleyip yanlış merkezden döndürüyordu.
- Dünya ölçeği ve eşya bağlamlarına özel mevcut dönüşümler korundu. Dünya görünümünde alt nokta yaklaşık 0.006 blok yukarıda kalır; zeminin içine gömülmemesi hedeflenir.

## Model istatistikleri

- 53 ayrı OBJ grubu.
- 26.032 üçgen.
- UV ve normal kayıtları her yüz için mevcut.
- Model sınırları yaklaşık X: -5.79..5.79, Y: 0.12..17.53, Z: -4.64..4.35.
- 10 doku dosyası; materyal adları Java yükleyicisiyle eşleştirildi.

## Yapılan kontroller

- OBJ yüz indeksleri, UV indeksleri ve normal indeksleri kontrol edildi.
- Pivot kayıtları ve materyal isimleri kontrol edildi.
- MTL içindeki doku yollarının mevcut dosyalara çözüldüğü kontrol edildi.
- Ön ve üç-çeyrek yazılımsal doku önizlemeleri oluşturuldu.
- Java model yükleyici ve renderer kodu statik olarak incelendi.

## Henüz doğrulanmayanlar

- Forge 1.20.1 derlemesi bu ortamda çalıştırılamadı: projede Gradle Wrapper yok, ortamda Gradle kurulu değil ve mevcut Java 21; hedef Java 17.
- Minecraft içinde dünya, GUI, birinci/üçüncü şahıs el pozisyonları, sol el, animasyon, ışık ve blok sınırlarında clipping testi yapılmadı.
- Yazılımsal önizlemeler Minecraft render motorunun birebir çıktısı değildir.

Bu rapor oyun içi kusursuzluk iddiası değildir. Son doğrulama Forge 1.20.1 / Java 17 ile oyunda yapılmalıdır.
