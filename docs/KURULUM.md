# RestartRelay 1.0.1 • Rynix

Planlı bakımda oyuncular Velocity üzerinde bekler. Sunucuyu kendi panelinden veya konsolundan durdurup başlatırsın. Eklenti sunucu işlemi başlatmaz, yedek almaz ve beklenmedik çöküşleri yönetmez.

Bakım sırasında yeni girişler bakım mesajıyla reddedilir. Komut verildiği anda bağlanmakta olan oyuncular da hazırlık sırasına alınır. Yalnızca beklemeye alınmış oyuncular otomatik döner. AuthMe kuruluysa konum ve menü geri yüklemesi için oturum açılması beklenir. Eklenti 20 tik arayla en fazla 120 kez yeniden kontrol eder.

LimboAuth, Velocity 4.3.1 + Paper 1.21.11 (LimboAPI 1.2.0) ve Velocity 4.4.1 + Paper 26.4.1 (LimboAPI 23 Aralık 2026 geliştirme derlemesi) ile denendi. Dönüşte parola yeniden sorulmaz. Velocity 4.4.2-SNAPSHOT ile denenen LimboAPI derlemeleri çalışmadı.

## Kurulum

1. Önce ayrı bir test ağı kullan. Java 25 ve modern forwarding kullan. 1.21.11 için Velocity 4.3.1, 26.x için Velocity 4.4.2-SNAPSHOT build 3 ile denendi. Paper 26.4.1, kararlı Velocity 4.4.1 ile de geçti. Paper 26.4.1 #94 beta sürümüdür. İstemci sürümünü sunucuyla eşleştir. Test edilen sunucu derlemeleri START-HERE.md içinde. Velocity bakım boyunca açık kalmalı.
2. Arka sunuculara doğrudan dış erişimi engelle. Resmî kılavuzlar için https://docs.papermc.io/velocity/security/ ve https://docs.papermc.io/velocity/player-information-forwarding/ adreslerine bak.
3. Sunucular kapalıyken RestartRelay-Velocity.jar dosyasını proxy'nin plugins klasörüne, RestartRelay-Paper.jar dosyasını ilgili her oyun sunucusunun plugins klasörüne koy.
4. İki tarafı da başlat. Velocity konsolunda “RestartRelay ready” mesajını kontrol et. Oyun sunucusu modern forwarding anahtarını config/paper-global.yml içinden okur. Anahtarı paylaşma.
5. Türkçe mesajlar için proxy'de plugins/restartrelay/relay.properties içindeki language değerini tr yap. Değişiklikleri uygulamak için ilgili sunucuyu bakım başlamadan önce yeniden başlat.
6. Proxy konsolunu kullan veya yalnızca güvendiğin yöneticilere proxy üzerinde restartrelay.admin yetkisini ver. /rr başka bir eklentide kullanılıyorsa /restartrelay yaz. Konsolda baştaki / işaretini kaldır.

## İlk deneme

Test oyuncusuyla Ender sandığı aç. Örnekteki lobby yerine Velocity'deki sunucu adını kullan.

    rr start lobby
    rr status

pending=0, failed=0, backend=0 ve waiting sayısının beklediğin oyuncu sayısına eşit olduğunu doğrula. Oyun sunucusunun kendi oyuncu listesini de kontrol et. Hata varsa sunucuyu açık tut, rr cancel lobby ile oyuncuları geri gönder. İki eklentinin çalıştığını, sürümleri, kanal filtrelerini ve modern forwarding ayarlarını kontrol et.

Sunucu boşaldığında normal şekilde kapat ve yeniden aç. Süreci zorla sonlandırma: oyuncu verisi beklemeye geçerken, sandıklar ise dünya kaydedilirken yazılır. Araya giren bir çökme, sandıktan yeni alınmış eşyayı iki yerde birden bırakabilir. Zorla kapatman gerekiyorsa herkes beklemeye geçtikten sonra oyun sunucusunun konsolunda save-all flush çalıştır.

Varsayılan ayarda sunucunun kapandığı görülüp ardından beş başarılı ping alınınca oyuncular geri döner. Reddedilen bağlantı hemen, yanıtsız kalan ping ise üst üste üç kez olunca kapanma sayılır. Ping yanıtı tüm eklentilerin hazır olduğunu garanti etmez. Elle onay için bakım öncesinde ready-pings=0 ayarla. Kesinti algılanmadıysa veya elle onay açıksa sunucu hazır olduğunda rr finish lobby kullan. Hem cancel hem finish aynı sunucuya dönüşü başlatır. Sunucu kapalıyken kullanma.

## Ayarlar

- Proxy ayarlarında preparations-per-second her turda kaç oyuncunun hazırlanacağını belirler (1–100, varsayılan 40). Onay süresi isteğin gönderildiği andan itibaren 10 saniyedir. pending, henüz hazırlanmayan oyuncuları ve devam eden dönüşleri de içerir.
- Proxy'de timeout-seconds bekleme sınırını (30–1800 saniye), returns-per-second saniyedeki bağlantı sayısını (1–100), ready-pings ise ardışık başarılı ping sayısını (0–60) belirler. Mesajlarda {server} sunucu adıdır.
- Oyun sunucusunda plugins/RestartRelay/config.yml içindeki expiry-minutes kayıt ömrüdür. Bekleme ve dönüş süresinin toplamından uzun tut. hide-messages standart giriş ve çıkış mesajlarını gizler. restore-views ekran kurtarmayı yönetir.
- allowed-menus varsayılan olarak boştur. Yalnızca menü açan parametresiz komutları ekle. Örneğin [shop, market]. İlk 400 ms içinde açılan envanter komutla ilişkilendirilir. Dönüşte komut oyuncu adına tekrar çalışır. Ödül, satın alma veya ayar değiştirme komutlarını ekleme. Alt sayfa korunmaz.
- restore-containers varsayılan olarak kapalıdır. Doğrudan envanter erişimi koruma eklentilerini atlayabilir. Arazi, sandık veya izin koruması kullanıyorsan kapalı tut. Yakınlık, yüklü bölge, blok türü ve vanilla kilidi kontrol edilir. Aynı türde yeni bir blok ayırt edilemez. Oyuncunun Ender sandığı ayrı değerlendirilir.
- Beklemeye geçerken oyuncunun açık ekranı kapatılır. İmleçteki ve üretim alanındaki eşyalar envantere döner. Envanter doluysa oyunun normal davranışıyla yere düşer.
- Dönüşte giriş penceresi, kaynak paketi ya da kurallar ekranı açan eklentiler için oyuncuya 180 saniye tanınır.
- force-location varsayılan olarak kapalıdır. Yalnızca giriş ve ışınlanma kurallarına uygunsa aç. Eşyalar kopyalanmaz.

Bakımda yeni girişler kısıtlanır. Zaman aşımı, sunucu hatası veya reddedilen bağlantı oyuncuyu ağdan düşürebilir. Beklerken ayrılan oyuncu kayıt süresi dolmadan tekrar girerse eski ekranı açılabilir. UUID, zaman, konum ve varsa ekran bilgisi plugins/RestartRelay/sessions içinde yerel JSON dosyalarında tutulur. Kayıt girişte tüketilir. Süresi geçmiş dosyalar açılışta temizlenir. Kaldırmak için sunucular kapalıyken iki JAR'ı çıkar.

Destek için https://github.com/Rynix01/RestartRelay/issues üzerinden sürümleri, tekrarlama adımlarını, rr status çıktısını ve ilgili günlükleri ilet. Anahtarları, IP adreslerini ve oyuncu kimliklerini gizle.
