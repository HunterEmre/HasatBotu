# 🌾 Hasat Botu

## APK'yı alma (ücretsiz, GitHub ile)
1. github.com'da yeni bir depo aç.
2. Bu klasörün içindekileri depoya yükle (Add file > Upload files).
3. `.github` klasörü gizli olduğu için yüklenmeyebilir. O durumda Add file > Create new file de,
   ad olarak `.github/workflows/apk.yml` yaz ve dosyanın içeriğini yapıştır.
4. Actions sekmesi > APK > son çalışma > Artifacts > HasatBotu-apk indir, zip'i aç.
   (Alternatif: klasörü Android Studio'da açıp Build > Build APK.)

## BlueStacks kurulumu
1. BlueStacks 5'te **Android 11 veya üstü** bir örnek kullan (Android 7/9 çalışmaz).
2. app-debug.apk dosyasını BlueStacks penceresine sürükle.
3. Uygulamayı aç > Erişilebilirlik iznini aç > Hasat Botu.
4. Çözünürlüğü sabit tut. Değişirse kayıtları yeniden yap.

## Hesap ayarlama
Uygulamada her hesap için ürün, süre, satış tipi, ambar, ağıl ve takipçi ayarını seç.
Hay Day'i aç, 🌾 > "Kayıt: Hesap 1" ve gerekli hareketleri bir kez yap:
- Turuncu katmanda her dokunuş/sürükleme kaydedilir ve oyuna iletilir. Bitince Kaydet.
- Kayda hep aynı ekran konumu ve yakınlaştırmayla başla; her kayıt başladığı ekrana dönmeli.
- Orak ve tohum sürüklemelerini tek hareketle yap (parmağı kaldırmadan). Çoklu parmak desteklenmez.
- "Dolu işareti": dolu uyarısı açıkken, yalnızca o uyarıda görünen bir noktaya dokun.
  Ambar ve ağıl için farklı ayırt edici noktalar seç.
- Birden fazla hesapta her hesap için "Bu hesaba geçiş" kaydı gerekir. Geçiş, herhangi bir
  hesaptayken çalışacak şekilde kaydedilmelidir.

🌾 > BAŞLAT. Durdurmak için ⏹.

## Sınırlar
- Bot kayıtlı hareketleri tekrarlar; tarlaları veya ürünleri görüntüden tanımaz.
- Dolu kontrolü tek piksel rengine bakar.
- Süre sayacı botu yeniden başlatınca sıfırlanır.

## Uyarı
Supercell kullanım şartları botları yasaklar. Hesap kalıcı olarak kapatılabilir.
