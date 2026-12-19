# MINI CHAOS REV27 — UBW Combat & Muyi Plush Model Fix

## Proje
- Baz: Rev26
- Minecraft: Forge 1.20.1
- Hedef Java: 17
- Mod ID: `mini_chaos`
- Mod kimliği, paket yapısı, kayıtlar, diğer yetenekler ve Rev26'daki Hollow Purple/Atomic kaynakları korundu.

## Unlimited Blade Works

### Saldırı düzeni
- Ultimate boyunca 5 salvo planlanır; her salvo 3 bağımsız `SwordFlight` üretir: toplam 15 saldırı kılıcı.
- Salvolar 78 tick aralıkla başlar. Salvo içindeki üç kılıç 3, 4 veya 5 tick aralıklı kademeli çıkış kullanır.
- Her kılıç Reality Marble çevresindeki dekoratif kılıç alanından ayrı bir sunucu uçuş kaydına sahiptir. 42 dekoratif çevre kılıcı kaldırılmadı; saldırı kılıçları onlarla aynı sistem değildir.
- Kılıçlar dekoratif alanın yüklü ve istemcide düşük kalite seviyesinde de görünen anıt konumlarından çıkar. İlk iki tick'te 0.68 blok yükselerek çevreden ayrılır, sonra hedefe doğru uçar.
- Beş salvo için farklı dikey/yatay yön sapmaları, hız bantları ve yaklaşma açıları tanımlandı. Kılıçların 3B modeli, yönü ve kendi ekseni etrafındaki dönüşü istemcide çizilir.
- Her kılıcın modeli `projectileId` üzerinden sabit 7 model çeşidinden birini alır; görüntülenen kılıç tipi kareler arasında rastgele değişmez.

### Hasar ve çarpışma
- 15 ham hasar payı binde-bir sabit nokta olarak tutulur: `14 × 123.333 + 123.338 = 1850.000`.
- İlgili değerlerin Java `float` sıralı toplamı da 1850.0f olarak kaynak kontrolünde doğrulandı.
- Hasar yalnızca sunucu tarafında, gerçek varlık AABB çarpışması doğrulandıktan ve aynı segmentteki blok ışını hedefin önünde duvar olmadığını doğruladıktan sonra `AbilityDamage.hurt` ile uygulanır.
- Kılıç başarılı ilk isabetten sonra tüketilir. Hasar olayı reddedilirse kılıç devam eder; aynı kılıç sonraki tick'lerde aynı hedefe tekrar vuramaz.
- Hedef seçimi tek hedefte 15 kılıcın da ona yönelmesine izin verir; birden fazla hedef varsa salvolardaki kılıçlar geçerli hedeflere dağıtılır. Her hedef sadece kendisine isabet eden kılıçların payını alır.
- İstemci, sunucu konum/yön paketlerini alır; düzeltme paketleri her 3 uçuş tick'inde gönderilir. Hasar isabeti ve kısa darbe/sönme görseli sunucunun belirlediği çarpışma konumuna bağlanır.

**Hasar notu:** 1850, zırh/direnç/hasar olayları azaltılmadan önceki toplam ham hasar girdisidir. `playerAttack` hasar kaynağı normal Minecraft zırh, direnç ve diğer savunma kurallarını uygular; bu nedenle zırhlı/hedefe özel savunması olan bir varlığın sağlık çubuğunda görülen can kaybı 1850'den düşük olabilir. 1850 sağlık kaybını doğrulamak için 1850'den fazla canı olan, zırhsız ve hasar bağışıklığı bulunmayan bir hedef gerekir.

## Muyi Plush model düzeltmesi
- Önceki üst saç hacmi çok geniş ve yüzün önüne taşan bir elipsoid olduğu için siyah silindir şapka gibi görünüyordu. Bu hacim kaldırıldı; daha küçük, kafatasının arka tarafına oturan bir saç tacı ve ayrı yumuşak saç tutamları eklendi.
- Yüzün turkuaz gözleri ve yan çiçek tokaları korunup yeni perçem parçalarıyla çerçevelendi. Uzun yan/arka saç ve turkuaz uçlar korunarak katmanlandırıldı.
- Model kökünün Y=0 olduğu, kafa pivotunun ise ayrı olarak Y=13 px olduğu dikkate alındı. Ayakların en alt noktası yaklaşık 0.08 px olduğundan mevcut doğru zemin ankrajı `Y=0.012` olarak tutuldu; yanlış bir 0.19 blok kaldırması uygulanmadı.
- BlockEntity render sınırı modelin gerçek yaklaşık 1.25 blok yüksekliğini kapsayacak şekilde güncellendi.
- Seçim/çarpışma şekli ayaklar, gövde, kafa ve uzun yan saç silüetine göre yeniden hizalandı. Eski fazla geniş render AABB'si daraltıldı.
- Idle nefes, göz kırpma, gülümseme, kol ve saç salınım animasyonları korundu.

## Kaynak kontrolü ve test durumu
- Kaynak seviyesinde: 5 × 3 salvo sayısı, 15 hasar girdisi, toplam 1,850,000/1000, Java float toplamı, blok rayı, swept AABB, gerçek sunucu hasar çağrısı, 42 dekoratif kılıç sabiti ve peluş pivot/zemin sınırları kontrol edildi.
- ZIP bütünlük testi paketleme sonrası çalıştırıldı.
- **Forge derlemesi çalıştırılamadı:** çalışma ortamında Gradle/Gradle Wrapper bulunmuyor. Yüklü Java 21; proje hedefi Java 17.
- **Minecraft oyun içi kabul testi yapılmadı.** Bu nedenle 15 isabetin gerçek bir boss üzerindeki doğrulanmış sağlık kaybı, duvar engellemesi, modelin farklı perspektiflerde görünümü ve zemin hizası test edilmiş sayılmaz.

Bu sürüm kaynak değişiklikleri ve statik kontroller içerir; derlenmiş veya oyunda doğrulanmış diye sunulmaz.
