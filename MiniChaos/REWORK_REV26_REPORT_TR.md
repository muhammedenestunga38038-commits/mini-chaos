# Mini Chaos — UBW, Hollow Purple ve Muyi Plush Rev26

**Hedef:** Minecraft Forge 1.20.1 · Java 17 · Mod ID `mini_chaos`

Bu revizyon, Rev25 kaynakları temel alınarak hazırlanmıştır. Proje adı, Mod ID, paket yapısı ve ilgisiz kayıtlar değiştirilmemiştir.

## 1. Unlimited Blade Works

- Reality Marble içindeki **42 dekoratif yer kılıcı** korunmuştur.
- Saldırı kılıçları, dekoratif modellerden ayrı ve sunucu tarafından simüle edilen mermilerdir.
- Her salvo üç ayrı 3B kılıç fırlatır. Kaynak noktaları, tüm istemci kalite ayarlarında görünen ilk 18 dekoratif kılıç arasından seçilir.
- Mermiler hedefe yönelir; her sunucu tikinde önceki ve yeni konum arasındaki süpürülmüş yol, canlı varlıkların AABB çarpışma kutularıyla kontrol edilir.
- Kılıç bir varlığa ilk temasında gerçek sunucu hasarı uygular ve tüketilir. Bir kılıç aynı hedefe tekrar tekrar hasar vermez.
- Dünya blokları için ayrı ışın kontrolü vardır; duvara önce çarpan kılıç duvarın arkasındaki hedefe hasar vermez.
- İstemciye konum/yön paketleri gönderilir. Uçuş kılıcı 3B geometriyle çizilir; temas noktasında kısa darbe halkaları, kıvılcımlar ve sönme animasyonu gösterilir.
- Mevcut gerçeklik alanı, gökyüzü ve kamera akışı korunmuştur; dört eski alan darbesi hasar kaynağı olarak kullanılmaz.

## 2. Hollow Purple

- Mevcut mavi/kırmızı yakınsama ve katmanlı enerji ışını korunup geliştirilmiştir.
- Işının önünde, ışın cephesiyle aynı 34 tiklik zaman çizelgesinde ilerleyen çok katmanlı 3B mor-beyaz enerji küresi ve dönen 3B enerji halkaları bulunur. Küre artık ışın boyunca döngü yapmaz; hedef noktada durur.
- Sunucu tarafındaki hasar cephesi, aynı ışın başlangıcını, yönünü ve ilerleme mesafesini kullanır.
- Hasar yarıçapı, merkez enerji tüpü ile iki görünür dış plazma kabuğunun en geniş olanını kapsayacak şekilde eşleştirilmiştir.
- Her geçerli hedef aynı kullanımda bir kez hasar alır.
- Açık olan blok temizleme sistemi, ışın cephesinin ilerlemesine bağlı sıralı iş kuyruğu kullanır; blok varlıkları ve kırılamaz bloklar atlanır, blok düşürülmez ve zorla chunk yüklenmez.

## 3. Muyi Plush

- Eski negatif Y ölçekli model kaldırılmış; yeni pozitif Y koordinatlı, bağımsız pivotlu model hiyerarşisi kurulmuştur.
- Oturur chibi peluş formu; yuvarlak kafa, gövde, ayrı kollar, bacaklar, yan/arka saç tutamları, turkuaz gözlü yüz, pembe yanaklar, koyu üniforma, altın düğmeler ve turkuaz çiçek tokalarıyla yeniden oluşturulmuştur.
- Baş, kollar ve saç grupları bağımsız boş pivot kemikleri üzerinden hareket eder. Nefes/baş hareketi, saç salınımı ve aralıklı göz kırpma/gülümseme uygulanır.
- Geometri taban düzleminin üstünde tanımlanmıştır; blok çarpışma şekli ve render AABB'si yeni siluete göre güncellenmiştir.

## 4. Önceki Cosmic Atomic değişikliği

Rev25'te eklenen 10 saniyelik sürekli hasar darbeleri korunmuştur. Bu revizyon Atomic sistemini yeniden yazmaz.

## 5. Doğrulama ve bilinen sınır

- ZIP arşivi paketlendikten sonra `unzip -t` ile kontrol edilmiştir.
- Java kaynakları `javac -source 17 -target 17 -proc:none` ile sözdizimi taramasından geçirilmiştir. Ortamda Forge/Minecraft bağımlılıkları bulunmadığından bu komut gerçek derleme yapamamış ve eksik paket/sınıf hataları üretmiştir; sözdizimi türündeki hata bildirimleri görülmemiştir.
- Bu çalışma ortamında Gradle, Gradle Wrapper, Forge bağımlılık önbelleği ve çalıştırılabilir Minecraft istemcisi bulunmadığından **Forge derlemesi ve oyun içi test yapılamamıştır**.
- Bu nedenle çarpışma mantığı ve model koordinatları kaynak kod üzerinden yeniden incelenmiş olsa da, oyun içinde farklı hedefler/bloklar/zemin yükseklikleri üzerinde doğrulandığı iddia edilmez. Kullanıcının oyun içi test şartı henüz kanıtlanmış değildir.

**Teslim durumu:** Kaynak kod revizyonu hazır; derleme ve oyun içi kabul testi bekliyor. Bu rapor, test edilmemiş özellikleri test edilmiş gibi sunmaz.
