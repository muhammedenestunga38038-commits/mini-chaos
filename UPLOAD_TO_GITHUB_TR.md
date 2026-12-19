# GitHub'a temiz yükleme

1. GitHub deposunun kökünde eski `MiniChaos` klasörü varsa tamamen silin. Eski Java sınıfları kalırsa derleme sırasında tekrar bulunabilir.
2. Bu paketteki `MiniChaos` klasörünü depo köküne yükleyin. `build.gradle` ve `settings.gradle`, `MiniChaos` klasörünün doğrudan içinde olmalıdır.
3. Bu paketteki `.github` klasörünü de depo köküne yükleyin; workflow yolu `.github/workflows/main.yml` olmalıdır.
4. Değişiklikleri commit/push edin. Actions, Java 17 ve Gradle 8.8 ile `MiniChaos` klasörünü derler ve JAR dosyasını artifact olarak yükler.

Depo yapısı şu şekilde görünmelidir:

```text
repository/
├── .github/
│   └── workflows/
│       └── main.yml
└── MiniChaos/
    ├── build.gradle
    ├── settings.gradle
    └── src/
```
