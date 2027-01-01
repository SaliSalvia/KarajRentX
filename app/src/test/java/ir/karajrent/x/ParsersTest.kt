package ir.karajrent.x

import ir.karajrent.x.data.entities.ListingEntity
import ir.karajrent.x.data.entities.Tri
import ir.karajrent.x.discovery.DistrictDictionary
import ir.karajrent.x.discovery.QueryShardAllocator
import ir.karajrent.x.discovery.ShardKind
import ir.karajrent.x.intelligence.*
import org.junit.Assert.*
import org.junit.Test

class ParsersTest {
    @Test fun numbers() {
        assertEquals(200_000_000L, PersianNumberParser.parseAll("۲۰۰ میلیون تومان").first().toman)
        assertEquals(1_500_000_000L, PersianNumberParser.parseAll("1.5 میلیارد").first().toman)
        assertEquals(2_500_000_000L, PersianNumberParser.parseAll("۲ میلیارد و ۵۰۰ میلیون").first().toman)
        assertEquals(200_000_000L, PersianNumberParser.parseAll("۲۰۰,۰۰۰,۰۰۰ تومان").first().toman)
        assertEquals(50_000_000L, PersianNumberParser.parseAll("۵۰۰,۰۰۰,۰۰۰ ریال").first().toman)
        assertEquals(200_000_000L, PersianNumberParser.parseAll("دویست میلیون").first().toman)
    }

    @Test fun rentTerms() {
        val t = RentParser.parse("آپارتمان ۸۵ متری، ودیعه ۲۰۰ میلیون، اجاره ماهانه ۸ میلیون تومان، قابل تبدیل")
        assertEquals(200_000_000L, t.depositToman)
        assertEquals(8_000_000L, t.rentMonthlyToman)
        assertEquals(Tri.YES, t.negotiable)
        val full = RentParser.parse("رهن کامل ۴۵۰ میلیون واحد دوخوابه")
        assertEquals(450_000_000L, full.fullMortgageToman)
        val bare = RentParser.parse("رهن ۱۵۰ اجاره ۷")
        assertEquals(150_000_000L, bare.depositToman)
        assertEquals(7_000_000L, bare.rentMonthlyToman)
        val before = RentParser.parse("۳۰۰ میلیون رهن و ۵ میلیون اجاره")
        assertEquals(300_000_000L, before.depositToman)
        assertEquals(5_000_000L, before.rentMonthlyToman)
        assertEquals(Tri.UNKNOWN, RentParser.parse("ودیعه ۱۰۰ میلیون").negotiable)
    }

    @Test fun rentTermsNearestLabelRegression() {
        // Old association logic handed 250 to «اجاره» and relied on a <50M swap; rent >= 50M stayed swapped.
        val t = RentParser.parse("ودیعه ۲۵۰ میلیون اجاره ماهانه ۶۰ میلیون کرج")
        assertEquals(250_000_000L, t.depositToman)
        assertEquals(60_000_000L, t.rentMonthlyToman)
        // An area number must never be hijacked by a nearby money label with no amount of its own.
        val n = RentParser.parse("آپارتمان ۸۵ متری، ودیعه توافقی، اجاره ۵ میلیون")
        assertNull(n.depositToman)
        assertEquals(5_000_000L, n.rentMonthlyToman)
    }

    @Test fun robotsWildcardRules() {
        val r = ir.karajrent.x.crawler.SitemapDiscovery.Robots(listOf("/my-divar/*", "/new", "/s/*/*?*q=*", "/adminbot"), emptyList())
        val allowed = { p: String -> ir.karajrent.x.crawler.SitemapDiscovery.allowed(r, p) }
        assertTrue(allowed("/v/abc/GXf2"))                       // ad pages are crawlable
        assertFalse(allowed("/my-divar/messages"))
        assertFalse(allowed("/new"))                              // prefix rule also blocks longer paths
        assertFalse(allowed("/newpost"))
        assertFalse(allowed("/s/tehran/rent/apartment?q=rahn"))
        assertTrue(allowed("/s/tehran/rent/apartment"))
        assertTrue(allowed("/about"))
    }

    @Test fun features() {
        val f = PropertyFeatureParser.parse("آپارتمان ۹۰ متری دو خوابه طبقه سوم از ۵ طبقه، پارکینگ دارد، بدون آسانسور، انباری، پکیج و کولر آبی، سال ساخت ۱۳۹۸")
        assertEquals(90, f.areaM2); assertEquals(2, f.bedrooms); assertEquals(3, f.floor); assertEquals(5, f.totalFloors); assertEquals(1398, f.buildYear)
        assertEquals(Tri.YES, f.parking); assertEquals(Tri.NO, f.elevator); assertEquals(Tri.YES, f.storage); assertEquals(Tri.UNKNOWN, f.terrace)
        assertTrue(f.heating!!.contains("پکیج")); assertTrue(f.cooling!!.contains("کولر آبی"))
    }

    @Test fun districts() {
        assertEquals("گوهردشت", DistrictDictionary.detect("اجاره آپارتمان در رجایی شهر کرج"))
        assertEquals("عظیمیه", DistrictDictionary.detect("عظیميه، خیابان اصلی"))
    }

    @Test fun canonical() {
        assertEquals("https://divar.ir/v/abc/AZxy12", PropertyFingerprint.canonicalUrl("https://www.divar.ir/v/abc/AZxy12/?utm_source=x"))
        assertEquals("divar.ir:AZxy12", PropertyFingerprint.sourceListingId("https://divar.ir/v/abc/AZxy12"))
    }

    private fun l(url: String, desc: String, area: Int = 80, beds: Int = 2, dep: Long = 200_000_000, floor: Int? = 2) = ListingEntity(
        canonicalUrl = url, sourceListingId = null, title = "اجاره آپارتمان", description = desc, district = "مهرشهر", propertyType = "آپارتمان", areaM2 = area,
        bedrooms = beds, floor = floor, totalFloors = null, buildYear = null, depositToman = dep, rentMonthlyToman = 5_000_000, fullMortgageToman = null,
        mortgageConversionTerms = null, collateralType = null, collateralAmountToman = null, guaranteeNotes = null, heating = null, cooling = null,
        imageUrl = null, imageHash = null, fingerprint = "x")

    @Test fun duplicates() {
        val text = "آپارتمان ۸۰ متری دو خوابه مهرشهر بلوار ارم نورگیر عالی ودیعه ۲۰۰ اجاره ۵ فقط خانواده"
        assertEquals(DuplicateLevel.CERTAIN, DuplicateResolver.compare(l("https://a.ir/1", text), l("https://b.ir/2", text)).level)
        // Same building, same price, different description → only probable, never auto-merged
        assertEquals(DuplicateLevel.PROBABLE, DuplicateResolver.compare(l("https://a.ir/1", text), l("https://b.ir/3", "واحد دیگری در همان مجتمع با شرایط مشابه")).level)
        // Different floor → distinct units
        assertEquals(DuplicateLevel.DISTINCT, DuplicateResolver.compare(l("https://a.ir/1", text), l("https://b.ir/4", text, floor = 4)).level)
    }

    @Test fun sharding() {
        val qs = (1..40).map { "اجاره آپارتمان $it کرج" }
        val plan = QueryShardAllocator.allocate(qs, listOf("exa", "tavily", "serphouse"), 0.15)
        val control = plan.filter { it.kind == ShardKind.CONTROL }
        assertEquals(6 * 3, control.size)
        assertEquals(34, plan.count { it.kind == ShardKind.EXCLUSIVE })
    }
}
