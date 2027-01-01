package ir.karajrent.x

import ir.karajrent.x.discovery.QueryPlanner
import ir.karajrent.x.intelligence.ListingClassifier
import ir.karajrent.x.intelligence.ListingClassifier.Kind
import ir.karajrent.x.intelligence.PostedDateParser
import ir.karajrent.x.intelligence.RentParser
import ir.karajrent.x.data.repositories.ListingIngestor
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Regressions built from the false positives in the user's screenshots (2027-01-01). */
class RelevanceTest {
    private fun k(url: String, title: String, text: String = "") = ListingClassifier.classify(url, title, text).kind
    private val now = LocalDate.of(2027, 1, 1).atStartOfDay(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli()
    private val day = 86_400_000L

    @Test fun realKarajAdsAreKept() {
        assertEquals(Kind.LISTING, k("https://divar.ir/v/apartment/AaBbCc12", "اجاره آپارتمان ۸۵ متری در گوهردشت",
            "کرج، گوهردشت. ودیعه ۲۰۰ میلیون، اجاره ماهانه ۸ میلیون تومان. دو خواب، پارکینگ و آسانسور. ۳ روز پیش در کرج"))
        assertEquals(Kind.LISTING, k("https://example.ir/ad/998877", "خانه ویلایی در بستی در کرج - 4 دی 1405",
            "رهن ۱۰ میلیون اجاره ۵ میلیون، ۱۰۵ متر، کرج"))
    }

    @Test fun newsAndGuidesAreDropped() {
        assertEquals(Kind.REJECT, k("https://www.isna.ir/news/1/", "منع اجاره تالار پذیرایی در کرج"))
        assertEquals(Kind.REJECT, k("https://site.ir/x", "هشدار به ساکنان تهران و کرج", "اجاره خانه در کرج"))
        assertEquals(Kind.REJECT, k("https://site.ir/karaj-guide", "راهنمای کامل محله‌های کرج برای اجاره", "اجاره کرج ودیعه ۲۰۰ میلیون"))
        assertEquals(Kind.REJECT, k("https://site.ir/best", "بهترین محله‌های کرج برای زندگی", "اجاره"))
        assertEquals(Kind.REJECT, k("https://site.ir/mag/tamdid", "تمدید اجاره نامه در کرج", "اجاره"))
        assertEquals(Kind.REJECT, k("https://site.ir/n", "مهلت ثبت نام مسکن استیجاری در کرج", "اجاره"))
    }

    @Test fun saleOtherCityAndEquipmentAreDropped() {
        assertEquals(Kind.REJECT, k("https://divar.ir/v/x/AAAA1111", "فروش آپارتمان ۷۶ متری در گوهردشت", "کرج قیمت کل ۳ میلیارد"))
        assertEquals(Kind.REJECT, k("https://divar.ir/v/x/AAAA2222", "رهن و اجاره آپارتمان در شاهین ویلا مشهد", "ودیعه ۱۰۰ میلیون اجاره ۵ میلیون ۸۰ متر"))
        assertEquals(Kind.REJECT, k("https://site.ir/o2", "اجاره دستگاه اکسیژن ساز در کرج", "اجاره روزانه ۵۰۰ هزار تومان"))
        assertEquals(Kind.REJECT, k("https://site.ir/shop", "رهن و اجاره مغازه در عظیمیه کرج", "ودیعه ۳۰۰ میلیون ۴۰ متر"))
        assertEquals(Kind.REJECT, k("https://site.ir/n2", "کشف ۱۰ دستگاه ماینر غیرمجاز در کرج"))
        assertEquals(Kind.REJECT, k("https://site.ir/mobl", "بهترین تعمیرات مبل در کرج"))
    }

    @Test fun districtNamesDoNotTripFilters() {
        assertEquals(Kind.LISTING, k("https://divar.ir/v/x/BBBB3333", "اجاره آپارتمان ۷۰ متری چهارصد دستگاه",
            "کرج، چهارصد دستگاه. ودیعه ۱۵۰ میلیون اجاره ۷ میلیون، یک خواب، مبله"))
    }

    @Test fun listPagesAreCrawledNotSaved() {
        assertEquals(Kind.INDEX, k("https://www.kilid.com/rent/karaj", "رهن و اجاره آپارتمان در عظیمیه کرج", "کرج"))
        assertEquals(Kind.INDEX, k("https://melk.ir/karaj", "خرید، فروش و رهن و اجاره آپارتمان در کرج", "کرج"))
    }

    @Test fun postedDates() {
        assertEquals(now - 3 * day, PostedDateParser.fromText("۳ روز پیش در کرج، گوهردشت", now))
        assertEquals(now - 14 * day, PostedDateParser.fromText("۲ هفته پیش", now))
        assertEquals(LocalDate.of(2026, 12, 25).atStartOfDay(ZoneId.of("Asia/Tehran")).toInstant().toEpochMilli(), PostedDateParser.fromText("ویلایی در کرج - 4 دی 1405", now))
        assertEquals(LocalDate.of(2027, 1, 1), LocalDate.of(PostedDateParser.jalaliToGregorian(1405, 10, 11).first, PostedDateParser.jalaliToGregorian(1405, 10, 11).second, PostedDateParser.jalaliToGregorian(1405, 10, 11).third))
        assertNotNull(PostedDateParser.parseHint("2026-12-20T10:00:00Z", now))
        assertNotNull(PostedDateParser.parseHint("Dec 20, 2026", now))
        assertNull(PostedDateParser.fromText("آپارتمان خانه نو", now))
    }

    @Test fun pricesAreNotHijackedByAreaYearOrRoomCounts() {
        // «اجاره آپارتمان ۸۵ متری» must not make the rent 85M; the area/room/year numbers are not money.
        val t1 = RentParser.parse("اجاره آپارتمان ۸۵ متری در گوهردشت\nکرج، گوهردشت. ودیعه ۲۰۰ میلیون، اجاره ماهانه ۸ میلیون تومان. دو خواب، پارکینگ و آسانسور.")
        assertEquals(200_000_000L, t1.depositToman)
        assertEquals(8_000_000L, t1.rentMonthlyToman)
        // A bare Jalali year right before «رهن» must not displace the written-out deposit.
        val t2 = RentParser.parse("خانه ویلایی در بستی در کرج - 4 دی 1405\nرهن ۱۰ میلیون اجاره ۵ میلیون، ۱۰۵ متر، کرج")
        assertEquals(10_000_000L, t2.depositToman)
        assertEquals(5_000_000L, t2.rentMonthlyToman)
        val t3 = RentParser.parse("اجاره آپارتمان ۸۰ متری\nکرج، عظیمیه. ودیعه ۲۰۰ میلیون، اجاره ماهانه ۸ میلیون تومان، ۸۰ متر، دو خواب")
        assertEquals(200_000_000L, t3.depositToman)
        assertEquals(8_000_000L, t3.rentMonthlyToman)
    }

    @Test fun adsOlderThan30DaysAreRefused() {
        val ing = ListingIngestor
        val url = "https://divar.ir/v/x/CCCC4444"
        val text = "کرج، عظیمیه. ودیعه ۲۰۰ میلیون، اجاره ماهانه ۸ میلیون تومان، ۸۰ متر، دو خواب"
        assertNull(ing.build(url, url, "اجاره آپارتمان ۸۰ متری", text, null, null, listOf("2026-11-01"), 30, now))
        assertNotNull(ing.build(url, url, "اجاره آپارتمان ۸۰ متری", text, null, null, listOf("2026-12-20"), 30, now))
        assertNotNull(ing.build(url, url, "اجاره آپارتمان ۸۰ متری", text, null, null, emptyList(), 30, now))
        assertNull(ing.build(url, url, "اجاره آپارتمان ۸۰ متری", "۲ ماه پیش در کرج. $text", null, null, emptyList(), 30, now))
    }

    @Test fun districtsRotateOverAllOfKaraj() {
        val seen = HashSet<String>()
        repeat(12) { i -> seen += QueryPlanner.districtsFor(ir.karajrent.x.settings.SearchPreferences(), i * 3 * 3_600_000L) }
        assertEquals(ir.karajrent.x.discovery.DistrictDictionary.canonicalNames.toSet(), seen)
    }
}
