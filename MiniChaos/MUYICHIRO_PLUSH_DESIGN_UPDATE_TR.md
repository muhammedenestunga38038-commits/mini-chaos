# Mini Chaos — Muichiro Plush Design Update

## Tasarım kaynağı
`docs/reference/MuichiroPlush_InGame_Design_Reference.png` dosyası, kullanıcının onayladığı Minecraft içi chibi peluş tasarımını referans olarak içerir. Oyun içinde düz ekran görüntüsü kullanılmaz; tasarım, mevcut hiyerarşik 3B peluş geometrisi ve yeni yüz/kumaş dokularıyla uygulanır.

## Değişiklikler
- Açık göz, göz kırpma ve gülümseme yüz atlasları yeniden çizildi. Eski yüz atlasındaki saç/ kulak görselleri yüzeyde ikinci bir saç katmanı oluşturuyordu; yeni atlaslar yalnızca yüz detaylarını içerir ve transparan arka plan kullanır.
- Gözler referans tasarıma uygun büyük turkuaz tonlara, koyu üst kirpiklere ve açık renk yansımalara sahip.
- Yanaklarda yumuşak pembe kumaş allığı, küçük burun ve ağız yer alır.
- Fleece dokusu ince, açık tonlu lif/dikiş dokusuyla yenilendi.
- Lacivert saç rengi daha okunaklı derin maviye, uçlar daha belirgin mint/turkuaz tonlara ayarlandı.
- Yüz katmanı yumuşak alpha karışımı için `entityTranslucent` ile çizilir.
- Item renderer dönüşümleri GUI, sabit sergileme, yerde, birinci şahıs sağ/sol el ve üçüncü şahıs sağ/sol el bağlamları için ayrı tutuldu. Modelin yerel yüzü -Z yönünde olduğundan item kamera yönüne bakması için her item bağlamında 180 derece Y dönüşü uygulanır.
- Birinci şahıs elde ölçek hafif büyütüldü ve model elin önüne alınarak elin yüzün içinden geçmesi riski azaltıldı.

## Korunanlar
- Block entity renderer ve item custom renderer kayıtları.
- Model hiyerarşisi, oturma pozu, nefes alma, kafa/saç salınımı ve göz kırpma zamanlaması.
- Blok yerleştirme yönü ve blok render sınırları.
- Yetenek sistemleri, kayıtlar, tuşlar, hasar değerleri ve bekleme süreleri.

## Kontroller
- PNG dosyaları Pillow ile açıldı; yüz atlaslarının 512x512 RGBA, fleece dokusunun 128x128 RGBA olduğu doğrulandı.
- Java kaynak dosyasında parantez eşleşmesi ve item display context dallarının ölçek ataması kontrol edildi.
- Forge derlemesi bu ortamda çalıştırılamadı: Gradle/Gradle Wrapper bulunmuyor ve ortamda Java 21 var; hedef Java 17.
- Minecraft oyun içi test yapılmadı. GUI, birinci/üçüncü şahıs elde tutma ve dünya yönü oyunda doğrulanmalıdır.
