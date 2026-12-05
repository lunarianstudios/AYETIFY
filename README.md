# Ayetify 2.0

Yapımcı: @enessftc · Lunarian Studios

Kilit ekranına / ana ekrana Arapça ayet + Türkçe meal + sure/ayet bilgisi koyan Android uygulaması.

## Özellikler
- Canlı duvar kağıdı: ekran her açıldığında (ve istenirse her 1/5/15 dk) yeni ayet + arka plan
- 5 hazır sahne (cami silüeti, gün batımı camisi, yıldızlı gece, İslami desen, sade) + 4 renk teması
- Kendi fotoğraflarınızı ekleme (rastgele/sırayla, karartma ayarı)
- 55 ayet: rastgele / sırayla / günün ayeti, favoriler, sadece favorilerden gösterme, paylaşma
- Yazı boyutu, konum, Türkçe meali gizleme
- Widget (dokununca sonraki ayet) ve alternatif olarak sabit duvar kağıdı (günlük otomatik)

## Derleme
GitHub Actions dosyası (.github/workflows/build.yml) APK'yı otomatik üretir.
Not: Her derleme farklı imza kullanabilir; eski sürümü kaldırıp yenisini kurun.

## Ayet eklemek
`app/src/main/assets/ayahs.json` dosyasına aynı formatta kayıt ekleyin.
Meal metinleri örnektir; yayınlamadan önce kullanım hakkı olan bir mealle değiştirip kontrol ettirin.

## Duvar Kağıdı Stüdyosu

Alt menüdeki **Stüdyo** sekmesi:

- Üstte canlı kilit ekranı önizlemesi (gerçek `WallpaperRenderer` ile çizilir; saat/tarih/alt öğeler yalnızca önizleme içindir).
- Arapça ve Türkçe (+ sure kaynağı) blokları önizlemede parmakla **ayrı ayrı sürüklenir**; dokunarak seçilir.
- Üst / Orta / Alt hazır konumları (Ayarlar sekmesindeki "Yazının konumu" ile aynı ayar).
- Her blok için yazı tipi, boyut, renk (palet + renk tonu) ve hizalama.
- Arka plan parlaklığı ve bulanıklığı (tüm sahneler ve fotoğraflar için).
- **Kaydet**: ayarları `Prefs`'e yazar; canlı duvar kağıdı, widget'taki önizleme ve sabit duvar kağıdı aynı ayarları kullanır.
  **Kaydet + Uygula**: ek olarak sabit duvar kağıdını hemen uygular. **Sıfırla**: taslağı varsayılana döndürür.

Arapça yazı tipleri `assets/fonts` altındadır (FreeSerif ve DejaVu Sans, Latin + Arapça alt kümesi; lisanslar `LICENSES.txt`).
