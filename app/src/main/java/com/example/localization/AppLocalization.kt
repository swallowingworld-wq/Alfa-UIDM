package com.example.localization

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import java.util.Locale

data class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val isRtl: Boolean = false
)

data class CountryOption(
    val code: String,
    val name: String,
    val defaultLanguageCode: String
)

object LocalizationCatalog {
    val supportedLanguages: List<AppLanguage> = listOf(
        AppLanguage("en", "English", "English"),
        AppLanguage("ur", "Urdu", "اردو", isRtl = true),
        AppLanguage("ar", "Arabic", "العربية", isRtl = true),
        AppLanguage("hi", "Hindi", "हिन्दी"),
        AppLanguage("zh", "Chinese", "中文"),
        AppLanguage("ja", "Japanese", "日本語"),
        AppLanguage("ko", "Korean", "한국어"),
        AppLanguage("fr", "French", "Français"),
        AppLanguage("de", "German", "Deutsch"),
        AppLanguage("es", "Spanish", "Español"),
        AppLanguage("pt", "Portuguese", "Português"),
        AppLanguage("ru", "Russian", "Русский"),
        AppLanguage("tr", "Turkish", "Türkçe"),
        AppLanguage("pa", "Punjabi", "ਪੰਜਾਬੀ / پنجابی"),
        AppLanguage("bn", "Bengali", "বাংলা"),
        AppLanguage("fa", "Persian", "فارسی", isRtl = true),
        AppLanguage("id", "Indonesian", "Bahasa Indonesia"),
        AppLanguage("it", "Italian", "Italiano"),
        AppLanguage("nl", "Dutch", "Nederlands"),
        AppLanguage("pl", "Polish", "Polski"),
        AppLanguage("vi", "Vietnamese", "Tiếng Việt"),
        AppLanguage("th", "Thai", "ไทย")
    )

    val supportedCountries: List<CountryOption> = listOf(
        CountryOption("US", "United States", "en"),
        CountryOption("PK", "Pakistan", "ur"),
        CountryOption("SA", "Saudi Arabia", "ar"),
        CountryOption("AE", "United Arab Emirates", "ar"),
        CountryOption("IN", "India", "hi"),
        CountryOption("GB", "United Kingdom", "en"),
        CountryOption("CN", "China", "zh"),
        CountryOption("JP", "Japan", "ja"),
        CountryOption("KR", "South Korea", "ko"),
        CountryOption("FR", "France", "fr"),
        CountryOption("DE", "Germany", "de"),
        CountryOption("ES", "Spain", "es"),
        CountryOption("BR", "Brazil", "pt"),
        CountryOption("RU", "Russia", "ru"),
        CountryOption("TR", "Turkey", "tr"),
        CountryOption("BD", "Bangladesh", "bn"),
        CountryOption("IR", "Iran", "fa"),
        CountryOption("ID", "Indonesia", "id"),
        CountryOption("CA", "Canada", "en"),
        CountryOption("AU", "Australia", "en")
    )

    fun detectSystemLanguageCode(): String {
        val code = Locale.getDefault().language.lowercase()
        return if (supportedLanguages.any { it.code == code }) code else "en"
    }

    fun isRtl(languageCode: String): Boolean =
        supportedLanguages.firstOrNull { it.code == languageCode }?.isRtl == true

    fun layoutDirectionFor(languageCode: String, forceRtl: Boolean?): LayoutDirection {
        val rtl = forceRtl ?: isRtl(languageCode)
        return if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    fun stringsFor(languageCode: String): AppStrings = when (languageCode) {
        "ur" -> AppStrings(
            appTitle = "الفا یو ڈی ایم",
            navHome = "ہوم",
            navDownloads = "ڈاؤن لوڈز",
            navDownloader = "میڈیا",
            navPlayer = "پلیئر",
            navTools = "ٹولز",
            navSettings = "ترتیبات",
            pasteUrlHint = "ڈائریکٹ یا ایم 3 یو 8 لنک پیسٹ کریں...",
            grabClipboard = "کلپ بورڈ",
            startDownload = "ڈاؤن لوڈ شروع کریں",
            batchAdd = "بیچ لنکس",
            activeSpeed = "لائیو رفتار",
            activeTransfers = "فعال ڈاؤن لوڈز",
            queuedItems = "قطار",
            completedItems = "مکمل",
            searchHint = "فائل، لنک یا قسم تلاش کریں...",
            allDownloads = "تمام",
            queueTab = "قطار",
            historyTab = "تاریخ",
            pause = "روکیں",
            resume = "جاری رکھیں",
            retry = "دوبارہ کوشش",
            delete = "حذف کریں",
            play = "چلائیں",
            inspectUrl = "میڈیا کی جانچ",
            downloadVideo = "ویڈیو ڈاؤن لوڈ",
            downloadAudio = "آڈیو ڈاؤن لوڈ",
            downloadTrack = "منتخب ٹریک",
            downloadSubtitles = "سب ٹائٹلز",
            generateAiSubtitles = "اے آئی سب ٹائٹل بنائیں",
            translateSubtitles = "اے آئی ترجمہ"
        )
        "ar" -> AppStrings(
            appTitle = "ألفا يو دي إم",
            navHome = "الرئيسية",
            navDownloads = "التنزيلات",
            navDownloader = "الوسائط",
            navPlayer = "المشغل",
            navTools = "الأدوات",
            navSettings = "الإعدادات",
            pasteUrlHint = "الصق رابط التنزيل المباشر أو M3U8...",
            grabClipboard = "الحافظة",
            startDownload = "بدء التنزيل",
            batchAdd = "دفعة روابط",
            activeSpeed = "السرعة الحية",
            activeTransfers = "النشطة",
            queuedItems = "في الانتظار",
            completedItems = "المكتملة",
            searchHint = "ابحث عن الملفات أو الروابط...",
            allDownloads = "الكل",
            queueTab = "قائمة الانتظار",
            historyTab = "السجل",
            pause = "إيقاف مؤقت",
            resume = "استئناف",
            retry = "إعادة المحاولة",
            delete = "حذف",
            play = "تشغيل",
            inspectUrl = "فحص الوسائط",
            downloadVideo = "تنزيل فيديو",
            downloadAudio = "تنزيل صوت",
            downloadTrack = "المسار المحدد",
            downloadSubtitles = "الترجمة",
            generateAiSubtitles = "إنشاء ترجمة بالذكاء الاصطناعي",
            translateSubtitles = "ترجمة بالذكاء الاصطناعي"
        )
        "es" -> AppStrings(
            appTitle = "Alfa UDM",
            navHome = "Inicio",
            navDownloads = "Descargas",
            navDownloader = "Medios",
            navPlayer = "Reproductor",
            navTools = "Herramientas",
            navSettings = "Ajustes",
            pasteUrlHint = "Pega un enlace directo o M3U8...",
            grabClipboard = "Portapapeles",
            startDownload = "Descargar",
            batchAdd = "Lote URLs",
            activeSpeed = "Velocidad",
            activeTransfers = "Activas",
            queuedItems = "En cola",
            completedItems = "Completadas",
            searchHint = "Buscar descargas...",
            allDownloads = "Todas",
            queueTab = "Cola",
            historyTab = "Historial",
            pause = "Pausar",
            resume = "Reanudar",
            retry = "Reintentar",
            delete = "Eliminar",
            play = "Reproducir",
            inspectUrl = "Analizar medio",
            downloadVideo = "Descargar Video",
            downloadAudio = "Descargar Audio",
            downloadTrack = "Pista elegida",
            downloadSubtitles = "Subtítulos",
            generateAiSubtitles = "Generar Subtítulos IA",
            translateSubtitles = "Traducir IA"
        )
        "fr" -> AppStrings(
            appTitle = "Alfa UDM",
            navHome = "Accueil",
            navDownloads = "Téléchargements",
            navDownloader = "Médias",
            navPlayer = "Lecteur",
            navTools = "Outils",
            navSettings = "Paramètres",
            pasteUrlHint = "Coller un lien direct ou M3U8...",
            grabClipboard = "Presse-papiers",
            startDownload = "Télécharger",
            batchAdd = "Lot d'URL",
            activeSpeed = "Vitesse",
            activeTransfers = "Actifs",
            queuedItems = "File",
            completedItems = "Terminés",
            searchHint = "Rechercher...",
            allDownloads = "Tous",
            queueTab = "File",
            historyTab = "Historique",
            pause = "Pause",
            resume = "Reprendre",
            retry = "Réessayer",
            delete = "Supprimer",
            play = "Lire",
            inspectUrl = "Analyser",
            downloadVideo = "Télécharger Vidéo",
            downloadAudio = "Télécharger Audio",
            downloadTrack = "Piste choisie",
            downloadSubtitles = "Sous-titres",
            generateAiSubtitles = "Sous-titres IA",
            translateSubtitles = "Traduction IA"
        )
        "hi" -> AppStrings(
            appTitle = "अल्फा यूडीएम",
            navHome = "होम",
            navDownloads = "डाउनलोड",
            navDownloader = "मीडिया",
            navPlayer = "प्लेयर",
            navTools = "टूल्स",
            navSettings = "सेटिंग्स",
            pasteUrlHint = "डायरेक्ट या M3U8 लिंक पेस्ट करें...",
            grabClipboard = "क्लिपबोर्ड",
            startDownload = "डाउनलोड शुरू करें",
            batchAdd = "बैच लिंक",
            activeSpeed = "लाइव स्पीड",
            activeTransfers = "सक्रिय",
            queuedItems = "कतार",
            completedItems = "पूर्ण",
            searchHint = "फ़ाइल या लिंक खोजें...",
            allDownloads = "सभी",
            queueTab = "कतार",
            historyTab = "इतिहास",
            pause = "रोकें",
            resume = "जारी रखें",
            retry = "पुनः प्रयास",
            delete = "हटाएं",
            play = "चलाएं",
            inspectUrl = "मीडिया जांचें",
            downloadVideo = "वीडियो डाउनलोड",
            downloadAudio = "ऑडियो डाउनलोड",
            downloadTrack = "चयनित ट्रैक",
            downloadSubtitles = "सबटाइटल",
            generateAiSubtitles = "AI सबटाइटल बनाएं",
            translateSubtitles = "AI अनुवाद"
        )
        "fa" -> AppStrings(
            appTitle = "آلفا یو دی ام",
            navHome = "خانه",
            navDownloads = "دانلودها",
            navDownloader = "رسانه",
            navPlayer = "پخش‌کننده",
            navTools = "ابزارها",
            navSettings = "تنظیمات",
            pasteUrlHint = "لینک مستقیم یا M3U8 را جای‌گذاری کنید...",
            grabClipboard = "کلیپ‌بورد",
            startDownload = "شروع دانلود",
            batchAdd = "دانلود گروهی",
            activeSpeed = "سرعت زنده",
            activeTransfers = "فعال",
            queuedItems = "صف",
            completedItems = "تکمیل‌شده",
            searchHint = "جستجوی فایل یا لینک...",
            allDownloads = "همه",
            queueTab = "صف",
            historyTab = "تاریخچه",
            pause = "توقف",
            resume = "ادامه",
            retry = "تلاش مجدد",
            delete = "حذف",
            play = "پخش",
            inspectUrl = "بررسی رسانه",
            downloadVideo = "دانلود ویدیو",
            downloadAudio = "دانلود صدا",
            downloadTrack = "ترک انتخابی",
            downloadSubtitles = "زیرنویس",
            generateAiSubtitles = "ساخت زیرنویس هوش مصنوعی",
            translateSubtitles = "ترجمه هوش مصنوعی"
        )
        else -> AppStrings()
    }
}

data class AppStrings(
    val appTitle: String = "Alfa UDM",
    val navHome: String = "Home",
    val navDownloads: String = "Downloads",
    val navDownloader: String = "Media",
    val navPlayer: String = "Player",
    val navTools: String = "Tools",
    val navSettings: String = "Settings",
    val pasteUrlHint: String = "Paste direct HTTPS, media, or M3U8 URL...",
    val grabClipboard: String = "Clipboard",
    val startDownload: String = "Download",
    val batchAdd: String = "Batch URLs",
    val activeSpeed: String = "Live Speed",
    val activeTransfers: String = "Active",
    val queuedItems: String = "Queued",
    val completedItems: String = "Completed",
    val searchHint: String = "Search files, URLs, formats...",
    val allDownloads: String = "All",
    val queueTab: String = "Queue",
    val historyTab: String = "History",
    val pause: String = "Pause",
    val resume: String = "Resume",
    val retry: String = "Retry",
    val delete: String = "Delete",
    val play: String = "Play",
    val inspectUrl: String = "Inspect Media",
    val downloadVideo: String = "Download Video",
    val downloadAudio: String = "Download Audio",
    val downloadTrack: String = "Selected Track",
    val downloadSubtitles: String = "Subtitles",
    val generateAiSubtitles: String = "Generate AI Subtitles",
    val translateSubtitles: String = "AI Translate"
)

val LocalAppStrings = staticCompositionLocalOf { AppStrings() }
