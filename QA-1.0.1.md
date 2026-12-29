# RestartRelay 1.0.1 · Test raporu

29 Aralık 2026 · Windows 11 dizüstü bilgisayar, Java 25. Test ağı yalnızca 127.0.0.1 üzerinde, çevrimdışı modda, modern forwarding ve yeni bir anahtarla çalıştı. Sunucular tek tek ve düşük öncelikte açıldı. Canlı sunucu kullanılmadı.

## Test edilen JAR çifti

Aşağıdaki "yeni çift" sonuçlarının tamamı bu iki dosyayla alındı. Testler 1.0.1-dev etiketiyle derlenen dosyalarla koşuldu. Yayımlanan 1.0.1 dosyalarında sürüm yazısı ve satır sonları dışında fark yok, sınıf dosyaları bayt bayt aynı. Yayın dosyalarıyla Paper 1.21.11 ve 26.4.1 matris testi yeniden denendi.

- RestartRelay-Paper.jar  `5b8d8e109706c2f70a9f95c940dfbc58bc35104b613189c822a1dfd5c3d0953e`
- RestartRelay-Velocity.jar  `0d6595d8d0f72db07877f4c40103f3e4c93edfeebdf79a5289348414ffa15dff`

Derleme artık tekrarlanabilir: aynı kaynak, satır sonları ve JDK aynı SHA-256 değerini verir. Karşılaştırma için kullanılan eski çift: Paper `b5ebe2dc23af…`, Velocity `d3acc724fc4a…`.

## Eski çiftte bulunan ve düzeltilen hatalar

| Hata | Eski çift | Yeni çift |
| --- | --- | --- |
| Bakım komutu verilirken girişi sürmekte olan oyuncular sunucuda kalıyor, durum satırı `pending=0 failed=0` gösteriyordu. | 24 oyuncudan 4'ü kaldı | Kalan 0. Hazırlık sürdükçe sunucudaki herkes sıraya alınıyor. |
| Kendi envanteri açıkken imleçte ya da 2x2 üretim alanında duran eşya, beklemeye geçerken yere düşüyordu. | 19 zümrüt yere düştü | Envantere döndü. Ekran, bağlantı kopmadan önce kapatılıyor. |
| Dönüşte giriş penceresini 15 saniyede tamamlayamayan oyuncu bakım mesajıyla atılıyordu. | 20 saniye bekleyen oyuncu atıldı | Aynı bekleme geçti. Süre 180 saniye. |
| Kısa süre yanıt vermeyen ama kapanmayan sunucu yeniden başlatılmış sayılıyor, oyuncular erken geri gönderiliyordu. | 5 saniyelik donmada 5 oyuncu geri gönderildi | 5 oyuncu da beklemede kaldı, sonraki gerçek yeniden başlatma algılandı. Yanıtsız ping üst üste üç kez olmadan kapanma sayılmıyor. |

## Sürüm matrisi · yeni çift

Her sürümde: yetkisiz başlatma denemesi, çift başlatma, bekleme, iptal, temiz yeniden başlatma, otomatik dönüş, aynı bağlantının korunması. Sunucunun gerçek oyuncu listesi her adımda kontrol edildi. Eşyalar yuva, adet ve NBT içeriğiyle karşılaştırıldı: özel ad, açıklama, büyü, hasar, PDC, dolu shulker, kitap, bohça, iksir, zırh, ikinci el, seviye ve etkiler.

| Sunucu | Proxy | Sonuç |
| --- | --- | --- |
| Paper 1.21.11 #133, Folia 1.21.11 #14, Canvas 1.21.11 #794 | Velocity 4.3.1 | Geçti |
| Paper 26.1.1 #29, 26.1.2 #74, 26.2 #135, 26.3 #278, 26.4 #71, 26.4.1 #94 | Velocity 4.4.2-SNAPSHOT #3 | Geçti |
| Paper 26.4.1 #94 | Velocity 4.4.1 #1 (kararlı) | Geçti |

26.1 ayrı bir sürüm olarak denenmedi. 26.1.1 ve 26.4 derlemeleri alfa, 26.4.1 beta.

## Hata senaryoları · yeni çift

Paper 1.21.11 ve Velocity 4.4.2-SNAPSHOT #3. ★ işaretliler Paper 26.4.1'de de koşuldu ve geçti.

- ★ 40 oyuncuyla grup hazırlığının ortasında iptal ve bitirme: kopma yok, herkes sunucuda.
- ★ Dönen 30 oyuncuyla aynı anda 10 tekrar giriş: geçti. Bekleme sırasında tekrar giriş ve aynı adla ikinci bağlantı reddedildi, bekleyen oyuncu etkilenmedi.
- ★ Hazırlık, bekleme ve dönüş sırasında rastgele kesilen bağlantılar, geç onaylayan ve hiç onaylamayan istemciler: kalan herkes döndü, bakım kaydı kapandı.
- ★ Komut verilirken bağlanan 24 oyuncu: 14'ü beklemeye alındı, 10'u bakım mesajıyla reddedildi, sunucuda kalan yok.
- Onayın 5 saniye gecikmesi: geçti. 11,5 saniye gecikmesi: 6 oyuncu `failed` sayıldı ve sunucuda kaldı, iptalden sonra kopma yok. Onay yoldayken iptal ve yeniden başlatma: geçti.
- Sunucu kapalıyken bitirme, dönüş sırasında çökme, 30 saniyelik zaman aşımı: oyuncular açıklamayla ayrıldı, bakım kaydı kapandı.
- Yanlış anahtar: `failed=3`, üç oyuncu da sunucuda kaldı. Bozuk oturum dosyası atlandı.
- İki sunucu birlikte yeniden başlatıldı: 5+5 oyuncu kendi sunucusuna döndü. Plansız kapanma yalnızca o sunucunun oyuncularını etkiledi.

## Eşya bütünlüğü · yeni çift

- ★ Açık ekranlar: kendi envanteri, 2x2 alan, Ender sandığı, çalışma masası, örs, büyü masası, köylü takası, sandık ve yarısı bırakılmış yığın. Toplamlar değişmedi, yere düşen olmadı. Ekran testi Folia ve Canvas'ta da geçti. Envanter tamamen doluyken imleçteki eşya oyunun normal davranışıyla yere düşer.
- ★ İki oyuncu ortak sandıkta sürekli tıklarken 6 bakım turu (biri yeniden başlatma): altı eşya türünün toplamları her turda aynı.
- Menü kuralları: Ender sandığı, kilitsiz sandık ve izinli menü açıldı. Kilitli sandık, parametreli komut, izinsiz menü, çalışma masası ve takas ekranı açılmadı.
- **Süreç zorla sonlandırılırsa eşya çoğalabilir.** Sandıktan yeni alınan 24 elmas, oyuncu kaydedildikten sonra sunucu öldürülünce 48 oldu. Aynı sonuç RestartRelay kullanılmadan normal çıkışta da görüldü: oyun, oyuncuyu ve sandığı ayrı zamanlarda kaydeder. Eklenti bunu düzeltmez. Herkes beklemedeyken `save-all flush` çalıştırılınca çoğalma olmadı.

## Yük ve bellek · yeni çift

| Deneme | Sonuç | Proxy tepe | Sunucu tepe |
| --- | --- | --- | --- |
| 500 oyuncu, seyirci modu, 1 yeniden başlatma | 11,5 sn'de 500 bekleyen, 80,4 sn'de 500 dönüş, 0 kopma | 458 MiB | 1736 MiB |
| 120 hareketli oyuncu, hayatta kalma modu, 1 yeniden başlatma + 2 elle dönüş | Üç turda 120/120 dönüş, 0 kopma. Hazırlık yaklaşık 3 sn, turlar 23–37 sn. Eşyalar aynı | 232 MiB | 1196 MiB |
| 25 oyuncu, yaklaşık 21 dakika, 25 bakım turu | 0 beklenmeyen kopma | 183 MiB | 1235 MiB |

- Hareketli testte her oyuncu saniyede 10 hareket paketi gönderdi, ara sıra menü açtı, tıkladı ve komut yazdı. Tüm oyuncuların envanteri, Ender sandığı, seviyesi ve etkileri öncesi ve sonrası karşılaştırıldı.
- Uzun ölçümde proxy'nin tam çöp toplama sonrası canlı belleği 13,8 MiB'den 13,7 MiB'ye geldi, geride bakım nesnesi kalmadı. Bekleme sırasında proxy işlemci kullanımı ortalama %0,5–1,4 oldu (%100 bir mantıksal çekirdek).
- Aynı ölçümde oyun sunucusunun canlı belleği 271 MiB'den 348 MiB'ye çıktı. Kaynağı ayrı testle arandı: hareketsiz 25 oyuncuyla 25 bakım turu 4 MiB ekledi, oyuncu nesnesi 25'te ve yüklü chunk 144'te kaldı. Bakımsız 60 saniyelik gezinme 22 MiB ekledi ve yüklü chunk 372'ye çıktı. Artış gezilen dünyayla uyumlu, oyuncu nesnesi birikmiyor.
- 120 oyunculu testte turlar arası ortalama tik süresi 25–30 ms oldu. Son 10 saniyelik pencerelerde 0,3–1 saniyelik tekil takılmalar görüldü, nedeni ayrıca ölçülmedi.
- Aynı dizüstünde çalışan istemci, proxy ve sunucuyla ölçüldü. Üretim kapasitesi bu sayılardan çıkarılamaz.

## Giriş ve uyumluluk eklentileri

| Eklenti | Sonuç |
| --- | --- |
| AuthMe 6.1.0, varsayılan giriş penceresi | Geçti. Kayıt ve giriş pencereden yapıldı, 1 ve 20 saniye beklendi, ekran yalnızca girişten sonra açıldı. Önceki rapordaki "pencere tamamlanamadı" sonucu, pencereyi hiç doldurmayan test istemcisinden kaynaklanıyordu. |
| ViaVersion ve ViaBackwards 5.13.2 | 26.4.1 protokolü Paper 1.21.11'de iptal ve yeniden başlatmadan geçti. `velocity-servers` altında lobby için 774 elle ayarlandı. |
| LimboAuth 1.1.14 geliştirme derlemesi, LimboAPI 1.2.0, Velocity 4.3.1, Paper 1.21.11 | Geçti. Dönüşte parola tekrar sorulmadı. Giriş ekranındayken bakım başlarsa oyuncu parolasından sonra bakım mesajıyla ayrılır. |
| LimboAuth 1.1.14 geliştirme derlemesi, LimboAPI 23 Aralık 2026 geliştirme derlemesi, Velocity 4.4.1, Paper 26.4.1 | Aynı senaryolardan geçti. |
| LimboAPI 1.2.0, Velocity 4.4.1 ve 4.4.2-SNAPSHOT #3 | **Çalışmadı.** RestartRelay olmadan da yüklenmiyor. |
| LimboAPI 23 Aralık derlemesi, Velocity 4.4.2-SNAPSHOT #3 | **Çalışmadı.** Yükleniyor ama başlatılırken `NativeSetupException` sınıfını bulamıyor, oyuncu giremiyor. |

## Test düzeneğinden kaynaklanan başarısızlıklar

Bunlar eklenti hatası değildi, düzeltilip tekrarlandı: NBT alan sırasının farklı eşya sayılması, saniyede yaklaşık 70 tıklamanın Paper paket sınırına takılması, yerçekimi taklit etmeyen istemcilerin uçuş korumasıyla atılması, LimboAuth IP sınırları ve sunucu listesine proxy sayacıyla aynı anda bakılması. Sonuncusu gerçek bir ayrıntıyı gösterdi: proxy `backend=0` dedikten hemen sonra sunucu son çıkışları hâlâ işliyor olabilir. Kapatmadan önce sunucunun kendi oyuncu listesine de bakın.

## Doğrulanmayanlar

- Gerçek Microsoft hesabıyla giriş ve premium hesaplarla LimboAuth.
- Bedrock ve Geyser. Dış erişimi kesen yalıtılmış bir ortam olmadığı için Geyser bu turda hiç başlatılmadı. Ayar dosyasında yerel adres ve kapalı STUN görünüyor, çalışırken doğrulanmadı.
- 26.4.1 grafik istemcisi ve ekranların görünümü. İstemciler protokol düzeyindeydi.
- Arazi koruma, ticari menü ve oyuncular arası takas eklentileri.
- Saatler süren çalışma, savaş ve yoğun dünya üretimi altında yük.
- Bakım sırasında proxy çökmesi: eklenti gidermez, oyuncular kopar.

## Yayımlanan 1.0.1 dosyaları

- RestartRelay-Paper.jar  `a024a6f5bd0b7e68c3163b26197965dd66ce3689c476a94f40fa03b55e32e6a3`
- RestartRelay-Velocity.jar  `4bd93dfb1d4f098881dcdc83799dea6551599ea27416e92cf0c47d5057196a77`
