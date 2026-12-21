MARKET DENETIM — ANDROID APK PROJESI
====================================

Bu klasor Android APK uretimi icin hazirdir (Capacitor 6 + Kamera izinleri).

YONTEM 1: BILGISAYARA HICBIR SEY KURMADAN BULUTTA APK URETME (EN KOLAY - 3 DK)
1. GitHub'da (github.com) yeni bir depo (repository) olusturun (orn. market-denetim).
2. Bu "market-denetim-apk" klasorundeki tum dosyalari (gizli .github klasoru dahil) o depoya yukleyin.
3. GitHub'da ust menuden "Actions" sekmesine girin.
4. "Android APK Olustur" gorevinin yesil tik olmasini bekleyin (~3 dakika).
5. Goreve tiklayin ve en alttaki "MarketDenetim-APK" dosyasini indirip telefonunuza kurun.

YONTEM 2: BU BILGISAYARDA YEREL APK URETME
Bilgisayarinizda su an Node.js, Java 17 ve Android Studio kurulu degildir.
Kurulduktan sonra bu klasorde sirasiyla su komutlari calistirin:
  npm install
  npx cap add android
  npx cap sync android
  npx cap open android
(Android Studio acildiginda Build > Build APK(s) secenegi ile APK olusturulur.)
