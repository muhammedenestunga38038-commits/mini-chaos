# Mini Chaos

Minecraft Java Edition 1.20.1 için Forge 47.2.0 ve Java 17 ile hazırlanmış Mini Chaos modu.

## Chaos Orb

- Creative sekmesi: Mini Chaos
- Sağ tıklama: beş normal yetenekten birini rastgele kullanır.
- R tuşu: Celestial Judgment Ultimate'ını başlatır.

## Celestial Judgment

Celestial Judgment, önceki Chaos Breaker Ultimate'ının yerine geçen sunucu tarafından yönetilen sinematik alan saldırısıdır.

- 5 saniyelik aktivasyon/şarj aşaması ve 45 saniyelik cooldown.
- Oyuncunun arkasında açılan boyut kapısı ve malzeme renkleri/kanat-kafa-kuyruk hareketleri bulunan sıkıştırılmış, gerçek çokgenli 3D kozmik ejderha modeli.
- Kanat çırpma/katlama, kafa hareketi, kükreme sırasında açılan çene ve kuyruk salınımı animasyonları.
- Ağızda enerji yükleme, katmanlı kozmik ışın ve geniş alan patlaması.
- Yerel oyuncu için çok açılı sanal kamera rayı, easing, FOV ve kamera sarsıntısı.
- Diğer oyunculara sahne/ejderha render senkronizasyonu; kamera yalnızca yeteneği kullanan oyuncuda değişir.
- 13 özgün, projeye eklenmiş özel ses efekti.
- Işın hasarı: 30; 30 blok uzunluk ve 13.6 blok toplam genişlik. Son patlama: 14.5 blok yarıçap, merkezde 45 hasara kadar ve güçlü geri savurma. Aynı hedef tek Ultimate sırasında en fazla bir kez hasar alır; kullanıcı ve müttefikler hariç tutulur. Patlama yakındaki canlı varlıklara hasar verir, dünya bloklarını yok etmez.
- Ultimate için vanilla parçacık patlamaları kullanılmaz; ana görseller özel 3D geometri ile çizilir.

## 3D kaynaklar

- Ejderha: `assets/mini_chaos/models/entity/celestial_judgment_dragon.mesh.gz` (OBJ kaynak geometrisinden dönüştürülmüş ve istemci başlangıcında önceden yüklenir).
- Chaos Orb: Forge OBJ model yükleyicisiyle gerçek küresel mesh, iki enerji halkası, kristal uçlar ve 16 karelik animasyonlu yüzey dokusu kullanır.

## Derleme

Proje kökünde `settings.gradle` ve `build.gradle` bulunmalıdır. Java 17 ve Gradle 8.8 ile `gradle build --no-daemon` komutunu çalıştırın.

Çıktı: `build/libs/mini_chaos-1.0.jar`
