package ir.karajrent.x.intelligence

import ir.karajrent.x.discovery.DistrictDictionary

/**
 * Decides whether a page is ONE residential rent/mortgage ad in Karaj, a list page worth crawling for ads,
 * or something to drop (news, guides, sale ads, shops/equipment, other cities).
 *
 * The old check accepted any page containing "اجاره" plus any number, which let in news ("منع اجاره تالار"),
 * guides ("راهنمای محله‌های کرج"), sale ads ("فروش آپارتمان ۷۶ متری"), equipment rental ("اجاره دستگاه اکسیژن")
 * and ads from Mashhad.
 */
object ListingClassifier {
    enum class Kind { LISTING, INDEX, REJECT }
    data class Verdict(val kind: Kind, val reason: String)

    private val newsDomains = listOf(
        "isna.ir", "irna.ir", "tasnimnews.com", "mehrnews.com", "farsnews.ir", "yjc.ir", "khabaronline.ir", "hamshahrionline.ir",
        "tabnak.ir", "entekhab.ir", "asriran.com", "donya-e-eqtesad.com", "eghtesadonline.com", "ecoiran.com", "imna.ir", "ilna.ir",
        "alborz.irib.ir", "iribnews.ir", "shahrekhabar.com", "bartarinha.ir", "namnak.com", "digikala.com", "aparat.com", "wikipedia.org",
        "snapp.ir", "basalam.com", "torob.com", "emalls.ir", "asriran.com", "virgool.io", "blogfa.com", "blog.ir",
    )
    private val articlePath = Regex("""(?i)/(?:blog|mag|magazine|news|article|articles|post|posts|tag|tags|category|categories|guide|wiki|question|questions|forum|faq|learn|academy|fa/news|content|help)(?:/|$|-)""")

    private val newsTitle = Regex("""هشدار|مهلت|ثبت\s*نام|کشف|منع|تمدید|دستگیر|پلیس|خبر|گزارش|بازار\s*مسکن|نرخ\s*(?:اجاره|رهن)|افزایش|کاهش|مستاجران|مستأجران|وام\s*(?:ودیعه|مسکن)|مصوبه|بخشنامه|دادخواه|سالگرد|شهرداری|استانداری|فرماندار|تورم""")
    private val guideTitle = Regex("""راهنما|بهترین|معرفی|آشنایی|چگونه|چطور|نکات|مزایا|معایب|چقدر|لیست\s*قیمت|قیمت\s*(?:روز|مسکن|خانه|آپارتمان|هر\s*متر)|محله\s*های|محلات|[?؟]|اصناف|آدرس\s*و\s*تلفن""")
    private fun words(vararg w: String) = Regex(w.joinToString("|") { "(?<!\\p{L})(?:$it)(?!\\p{L})" })
    /** Checked on the title only: shops, offices, halls, equipment, services, short-stay. */
    private val nonHousingTitle = words("اکسیژن\\s*ساز", "اکسیژن", "دستگاه", "ماینر", "خودرو", "ماشین", "اتومبیل", "تالار", "سالن", "مغازه", "تجاری", "اداری",
        "دفتر\\s*کار", "دفتر", "سوله", "کارگاه", "انبار", "زمین", "باغ", "باغ\\s*ویلا", "تعمیر", "تعمیرات", "مبل", "مبلمان", "لباس", "ظروف", "جرثقیل", "لودر",
        "آمبولانس", "ویلچر", "تخت", "لپ\\s*تاپ", "دوربین", "میز", "صندلی", "کافه", "رستوران", "سوپرمارکت", "آرایشگاه", "باشگاه", "استخر", "مطب",
        "داروخانه", "هتل", "اقامتگاه", "روزانه", "شبانه", "شبانه\\s*روزی", "کمپ", "غرفه", "کیوسک", "آشپزخانه\\s*صنعتی")
    /** Checked on the first part of the page as well: things that are never a home. */
    private val nonHousingStrong = words("اکسیژن\\s*ساز", "ماینر", "جرثقیل", "لودر", "آمبولانس", "ویلچر", "تالار\\s*پذیرایی", "خودرو", "اتومبیل")
    private val saleWord = Regex("""فروش|خرید|معاوضه|مشارکت\s*در\s*ساخت|پیش\s*فروش|معامله""")
    private val rentWord = Regex("""اجاره|رهن|ودیعه|پول\s*پیش|کرایه""")
    private val aggregatorTitle = Regex("""خرید\s*(?:,|و)?\s*فروش\s*(?:,|و)?\s*(?:و\s*)?(?:رهن|اجاره)|(?:رهن|اجاره)\s*(?:و\s*(?:رهن|اجاره)\s*)?(?:خانه|آپارتمان|ملک|منزل|واحد)(?:\s*و\s*(?:خانه|آپارتمان|ویلا|ویلایی))*\s*(?:ویلایی\s*)?(?:حیاط\s*دار\s*)?در\s|آگهی\s*های|ارزیابی\s*هوشمند""")
    private val otherCities = listOf(
        "تهران", "مشهد", "اصفهان", "شیراز", "تبریز", "قم", "اهواز", "رشت", "ساری", "قزوین", "همدان", "کرمان", "یزد", "ارومیه", "اراک",
        "زنجان", "گرگان", "کیش", "شهریار", "هشتگرد", "نظرآباد", "اندیشه", "پرند", "اسلامشهر", "ملارد", "شهر قدس", "چالوس", "نوشهر",
        "بندرعباس", "کرمانشاه", "سمنان", "بابل", "آمل", "لاهیجان", "خرم آباد", "بجنورد", "بوشهر", "سنندج", "ایلام", "بیرجند", "زاهدان",
        "ساسانی", "وکیل آباد", "هاشمیه", "سجاد", "قاسم آباد", "پونک", "سعادت آباد", "جنت آباد",
    )
    private val residential = Regex("""آپارتمان|واحد|ویلایی|ویلا|خانه|منزل|سوئیت|سوییت|پنت\s*هاوس|طبقه|خوابه|خواب|حیاط""")

    fun classify(url: String, title: String, text: String): Verdict {
        val domain = PropertyFingerprint.domain(url)
        if (newsDomains.any { domain == it || domain.endsWith(".$it") }) return Verdict(Kind.REJECT, "news/shop domain")
        val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault("")
        if (articlePath.containsMatchIn(path)) return Verdict(Kind.REJECT, "article url")

        val tt = stripDistricts(PersianNormalizer.normalize(title))
        val body = PersianNormalizer.normalize(text)
        val all = "$tt $body"
        val head = stripDistricts("$tt ${body.take(600)}")

        if (newsTitle.containsMatchIn(tt)) return Verdict(Kind.REJECT, "news")
        if (guideTitle.containsMatchIn(tt)) {
            // "بهترین محله‌های X برای اجاره" and "لیست قیمت" pages are articles; a listing category page is handled as INDEX below.
            return if (aggregatorTitle.containsMatchIn(tt) && !Regex("""راهنما|بهترین|معرفی|چقدر|[?؟]""").containsMatchIn(tt)) Verdict(Kind.INDEX, "list page") else Verdict(Kind.REJECT, "guide/article")
        }
        if (nonHousingTitle.containsMatchIn(tt) || nonHousingStrong.containsMatchIn(head)) return Verdict(Kind.REJECT, "not residential")

        // City: must be Karaj, and not mainly another city.
        val karajCount = Regex("""کرج|karaj""", RegexOption.IGNORE_CASE).findAll(all).count()
        val district = DistrictDictionary.detect("$title $text")
        val otherInTitle = otherCities.any { it in tt } && "کرج" !in tt
        if (otherInTitle) return Verdict(Kind.REJECT, "other city")
        val otherCount = otherCities.sumOf { c -> Regex(Regex.escape(c)).findAll(body.take(3000)).count() }
        if (karajCount == 0 && district == null) return Verdict(Kind.REJECT, "not karaj")
        if (otherCount > karajCount + 1 && otherCount >= 3) return Verdict(Kind.REJECT, "other city")

        val titleRent = rentWord.containsMatchIn(tt)
        val titleSale = saleWord.containsMatchIn(tt)
        if (titleSale && aggregatorTitle.containsMatchIn(tt)) return Verdict(Kind.INDEX, "mixed sale/rent list")
        if (titleSale && !titleRent) return Verdict(Kind.REJECT, "sale ad")
        if (!titleRent && !rentWord.containsMatchIn(body.take(1500))) return Verdict(Kind.REJECT, "no rent intent")
        if (!residential.containsMatchIn(all)) return Verdict(Kind.REJECT, "not residential")

        val terms = RentParser.parse("$title\n$text")
        val f = PropertyFeatureParser.parse("$title\n$text")
        if (f.propertyType == "تجاری/اداری") return Verdict(Kind.REJECT, "commercial")
        val money = plausible(terms)
        val amounts = PersianNumberParser.parseAll(body.take(8000)).size
        val areas = Regex("""\d{2,4}\s*متر""").findAll(body.take(8000)).count()
        // Many prices and many sizes on one page = a list of ads, not an ad.
        if (amounts >= 8 && areas >= 5) return Verdict(Kind.INDEX, "many ads on page")
        if (aggregatorTitle.containsMatchIn(tt) && PropertyFingerprint.sourceListingId(url) == null) return Verdict(Kind.INDEX, "list page")

        val hasProperty = f.areaM2 != null || f.bedrooms != null
        val singleAdUrl = PropertyFingerprint.sourceListingId(url) != null
        return when {
            money && (hasProperty || f.propertyType != null) -> Verdict(Kind.LISTING, "ok")
            terms.negotiable == ir.karajrent.x.data.entities.Tri.YES && hasProperty && singleAdUrl -> Verdict(Kind.LISTING, "ok (توافقی)")
            singleAdUrl -> Verdict(Kind.REJECT, "no price")
            else -> Verdict(Kind.INDEX, "no price, maybe list")
        }
    }

    /** Neighbourhood names like «چهارصد دستگاه» or «باغستان» must not trip the keyword filters. */
    private fun stripDistricts(t: String): String = t.replace(Regex("""چهارصد\s*دستگاه|400\s*دستگاه|باغستان|شاهین\s*ویلا|دهقان\s*ویلا|مهر\s*ویلا|گلشهر\s*ویلا"""), " محله ")

    private fun plausible(t: RentTerms): Boolean {
        val dep = t.depositToman?.takeIf { it in 1_000_000L..50_000_000_000L }
        val rent = t.rentMonthlyToman?.takeIf { it in 200_000L..1_000_000_000L }
        val full = t.fullMortgageToman?.takeIf { it in 5_000_000L..100_000_000_000L }
        return dep != null || rent != null || full != null
    }
}
