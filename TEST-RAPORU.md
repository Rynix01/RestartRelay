# RestartRelay 1.0.0 • test raporu

Yerel deneme ortamı yalnızca 127.0.0.1 üzerinden çalıştı. Java 25, Velocity 4.3.1, modern forwarding ve minecraft-protocol 1.68.0 kullanıldı. Test istemcisi Java Edition 1.21.11 protokolüyle bağlandı. Test ağındaki kimlik doğrulama çevrimdışıydı. Üretim sunucuları kullanılmadı.

## İlk sürüm adayında protokol testleri

| Sunucu | Proxy bekleme süresi | Otomatik dönüş | Elle dönüş | Ender sandığı |
|---|---:|---|---|---|
| Paper 1.21.11 #133 | 37 sn | Geçti | Geçti | İki dönüşte de açıldı |
| Folia 1.21.11 #14 | 35 sn | Geçti | Geçti | İki dönüşte de açıldı |
| Canvas 1.21.11 #794 | 41 sn | Geçti | Geçti | İki dönüşte de açıldı |

Her turda başlangıçta açılan Ender sandığı, sunucunun temiz şekilde kapatılıp yeniden açılmasından sonra ve ikinci bir bakımın elle sonlandırılmasından sonra kontrol edildi. İstemci günlüklerinde üç ayrı pencere açılışı, iki bekleme geçişi ve üç bağlantı yapılandırması görüldü. Proxy'ye yeniden giriş yapılmadı.

## Ek senaryolar • Canvas

- İki oyuncu aynı anda bekledi. Durum çıktısı pending=0 waiting=2 failed=0 backend=0 oldu.
- Türkçe bekleme metni istemciye ulaştı. İptal komutuyla iki oyuncu birer saniye arayla geri gönderildi.
- İkinci bakımda test için 30 saniyeye ayarlanan zaman aşımı iki bağlantıyı da Türkçe açıklamayla kapattı. Varsayılan 900 saniye.
- Hatalı eklenti anahtarıyla onay alınamadığında oyuncu sunucuda kaldı. Proxy waiting=0 failed=1 backend=1 bildirdi.

## Kapsam dışında

Yoğun bağlantı yükü, üçüncü taraf menüler, fiziksel sandık korumaları, farklı Velocity sürümleri ve çevrimiçi kimlik doğrulama doğrulanmadı. Üçüncü taraf menüleri ve fiziksel sandıklar varsayılan olarak kapalıdır.

## 1.0.0 son derleme • Görsel test

Paper 1.21.11 #133 ve Velocity 4.3.1 ile ayrı bir Java Edition 1.21.11 test istemcisi kullanıldı. Hazırlık, bekleme, bağlantı kontrolü ve dönüş ekranları oyun içinden kaydedildi. İngilizce testte on başarılı ping ayarıyla bekleme 58 saniye sürdü. Ender sandığı otomatik açıldı. Bakım öncesi ve sonrası 13 dolu yuvadaki eşya kimlikleri ve sayıları eşleşti. Folia ve Canvas testleri önceki arayüzle yapıldı.

## Son derlemenin SHA-256 değerleri

- RestartRelay-Paper.jar
  `e6edeffd28b036000d467f32a47954ded34696bc539bf65d6013149716690278`
- RestartRelay-Velocity.jar
  `747990a1bf3d315b587ea2108f08e061eda90fcb78988f20daedfc5c403b2c48`
