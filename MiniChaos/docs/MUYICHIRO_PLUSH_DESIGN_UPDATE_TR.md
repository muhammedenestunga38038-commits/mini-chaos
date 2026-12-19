# Muyichiro Peluş Tasarımı — Oyun İçi Güncelleme

## Referans
Kullanıcının onayladığı chibi Minecraft peluş görseli `docs/reference/MuichiroPlush_InGame_Design_Reference.png` konumunda kaynak referans olarak eklendi. Oyun içinde düz ekran görüntüsü bindirme yapılmadı; tasarım mevcut 3B peluş gövdesine yeni yüz/kumaş dokuları ve item görünümü dönüşümleriyle uyarlandı.

## Değişiklikler
- `muichiro_plush_face_open.png`, `muichiro_plush_face_blink.png`, `muichiro_plush_face_smile.png` 512x512 transparan yüz atlasları olarak yeniden çizildi.
- Eski atlasların içinde bulunan saç/ kulak görseli kaldırıldı; böylece 3B modelin gerçek saç geometrisiyle üst üste binen ikinci saç katmanı oluşturulmaz.
- Turkuaz iris, koyu üst kirpik, göz yansıması, yumuşak pembe yanak, küçük burun ve ağız tasarımı eklendi.
- `plush_fleece_rev29.png` ince kumaş lifleriyle yenilendi.
- Saç paleti koyu lacivert ve daha belirgin mint/turkuaz uçlara ayarlandı; üniformanın gövde tonu da biraz açıldı.
- Yüz overlay'i transparan tonları korumak için `RenderType.entityTranslucent` ile çiziliyor.
- GUI, yerde, sabit sergileme, birinci şahıs sağ/sol el, üçüncü şahıs sağ/sol el ve kafa bağlamları için ayrı dönüşüm/ölçek/konumlar kullanılıyor.
- Modelin yüzü yerel -Z yönünde olduğu için item kamera tarafına çevirmek amacıyla item gösterim bağlamlarına 180° Y dönüşü eklendi. Birinci şahıs elde ölçek ve Z ofseti biraz artırıldı; elin yüzü kapatma ihtimali azaltıldı.

## Değişmeyenler
- Dünya block renderer kayıtları, BEWLR item renderer kayıtları, blockstate yönü, yetenekler ve oyun mantıkları değiştirilmedi.
- Mevcut oturur 3B model, bağımsız pivotlar, nefes alma, saç salınımı ve göz kırpma akışı korundu.

## Kontroller
- Dört yeni/yenilenmiş PNG dosyası PIL ile açıldı; yüz atlasları 512x512 RGBA, fleece 128x128 RGBA.
- 10 kaynak JSON dosyasının tamamı parse edildi.
- Güncellenen Java renderer dosyasında parantez/köşeli parantez/süslü parantez dengesi kontrol edildi.
- ZIP `unzip -t` ile bütünlük kontrolünden geçti.
- Forge/Java 17 derlemesi yapılmadı: bu ortamda Gradle ve `gradlew` yok; kurulu Java 21. Minecraft görsel testi de yapılmadı.

## Oyunda kontrol
Eski yerleştirilmiş blok önceki `FACING` yönünü saklar. Yeni yüz dönüşünü kontrol etmek için eski peluşu kırıp oyuncu peluşa bakarken yeniden yerleştirin. GUI ve iki el görünümü de oyun içinde ayrıca kontrol edilmelidir.
