# TudyLeaderboard

Öldürme, ölüm, para, shard, oynama süresi, kırılan/koyulan blok ve mob öldürme kategorilerinde 10 sayfalık sıralama ve oyuncu arama eklentisi.

## Öne Çıkan Özellikler

- 8 farklı liderlik kategorisi (Para, Shard, Öldürme, Ölüm, Oynama Süresi, Kırılan Blok, Koyulan Blok, Mob)
- Her sayfada oyuncunun kendi kafası ve mevcut sırasının gösterimi
- Paper Dialog API üzerinden oyuncu adıyla sıralama arama
- Hızlı para sıralaması için doğrudan `/baltop` komutu

## Komutlar

| Komut | Türkçe Alias | Açıklama |
| :--- | :--- | :--- |
| `/leaderboard [kategori]` | `/siralama, /lb` | Liderlik tablosu menüsünü açar |
| `/baltop` | `/zenginler, /paratop` | Doğrudan para sıralamasını açar |
| `/tudyleaderboard reload` | `—` | Yapılandırma ve mesaj dosyalarını yeniler |

## Yetkiler (Permissions)

| Yetki | Varsayılan | Açıklama |
| :--- | :---: | :--- |
| `tudyleaderboard.admin` | `op` | Eklenti yapılandırmasını yenileme yetkisi |

## Kurulum

### Gereksinimler
- Paper 26.4.1+ & Java 25
- Vault (opsiyonel)
- TudyShard (opsiyonel)

### Adımlar
1. En güncel `TudyLeaderboard-1.0.jar` dosyasını [Releases](https://github.com/TudyProjects/TudyLeaderboard/releases/latest) sayfasından indirin.
2. İndirdiğiniz `.jar` dosyasını sunucunuzun `plugins/` klasörüne atın.
3. Sunucuyu başlatın; `plugins/TudyLeaderboard/` altında yapılandırma ve veri dosyaları otomatik oluşturulur.
4. `config.yml` üzerinden ayarları ve isteğe bağlı `auto-update: true` otomatik güncelleme seçeneğini düzenleyin.

---
**Geliştirici:** `tudy314` · **Seri:** [TudyProjects](https://github.com/TudyProjects)
