# Piksel Yardımcı

Oyundaki 16x16 / 32x32 blok boyama ekranını resimden otomatik boyar.

## Derleme (GitHub)
1. Bu klasörün içindekileri bir GitHub deposuna yükle.
2. Depoda Actions sekmesi > "Build APK" çalışır (ya da "Run workflow").
3. Bitince çalıştırma sayfasının altındaki "app-debug" dosyasını indir, içinden APK çıkar.

## Düzeltmeler
- Boyut: 16x16 / 32x32 yalnızca ana ekrandan senin seçtiğinle değişir. Boyama başlarken kopyalanır, iş bitene kadar sabittir.
- Sayım: toplam piksel + şeffaf = n*n. Boyama, her dokunuş gerçekten tamamlanınca sayar ve sonunda "boyanan/beklenen" yazar.
