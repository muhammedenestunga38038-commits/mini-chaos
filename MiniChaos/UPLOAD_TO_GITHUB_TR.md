# GitHub'a temiz yükleme

1. Depoda eski `MiniChaos` klasörünü tamamen silin. Bu adım önemli: eski sınıflar klasörde kalırsa GitHub onları da derlemeye devam eder.
2. Bu paketteki yeni `MiniChaos` klasörünü depo köküne yükleyin.
3. Paketteki `.github/workflows/build.yml` dosyasını deponun kökündeki `.github/workflows/build.yml` konumuna koyun.
4. Değişiklikleri commit/push edin. Actions, Java 17 ve Gradle 8.8 ile kökteki `MiniChaos` klasörünü derler.

`MiniChaos` içindeki `.github` klasörü yalnızca proje arşivinde kalmışsa GitHub workflow'u olarak dikkate alınmaz; kullanılacak workflow depo kökündeki `.github/workflows/build.yml` dosyasıdır.
