# Mini Chaos

Minecraft Java Edition 1.20.1 için Forge 47.2.0 ve Java 17 ile hazırlanmış Mini Chaos modu.

## Chaos Orb

- Creative sekmesi: Mini Chaos
- Sağ tıklama: beş normal yetenekten birini rastgele kullanır.
- R tuşu: Celestial Judgment Ultimate'ını başlatır.

## Celestial Judgment

Celestial Judgment, önceki Chaos Breaker Ultimate'ının yerine geçen sunucu tarafından yönetilen sinematik alan saldırısıdır.

- 5 saniyelik aktivasyon/şarj aşaması ve 45 saniyelik cooldown.
- Oyuncunun arkasında açılan boyut kapısı ve parçalı, prosedürel 3D kozmik ejderha modeli.
- Kanat, boyun, kafa, çene, kuyruk, bacak ve pençe animasyonları.
- Ağızda enerji yükleme, katmanlı kozmik ışın ve geniş alan patlaması.
- Yerel oyuncu için çok açılı sanal kamera rayı, easing, FOV ve kamera sarsıntısı.
- Diğer oyunculara sahne/ejderha render senkronizasyonu; kamera yalnızca yeteneği kullanan oyuncuda değişir.
- 13 özgün, projeye eklenmiş özel ses efekti.
- Işın hasarı sunucuda bir kez uygulanır; 12 hasar, 30 blok uzunluk, 10 blok toplam genişlik, kullanıcı ve müttefikler hariç.
- Ultimate için vanilla parçacık patlamaları kullanılmaz; ana görseller özel 3D geometri ile çizilir.

## Derleme

Proje kökünde `settings.gradle` ve `build.gradle` bulunmalıdır. Java 17 ve Gradle 8.8 ile `gradle build --no-daemon` komutunu çalıştırın.

Çıktı: `build/libs/mini_chaos-1.0.jar`
