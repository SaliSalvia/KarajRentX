package ir.karajrent.x.discovery

/** Generates Persian and Latin query variants using housing-market vocabulary. */
object QueryExpansionEngine {
    val baseTerms = listOf("اجاره آپارتمان", "رهن و اجاره", "اجاره خانه", "رهن کامل", "اجاره منزل", "اجاره واحد", "آپارتمان اجاره ای")
    val ownerTerms = listOf("از مالک", "بدون واسطه", "مالک مستقیم")
    val financeTerms = listOf("ودیعه کم", "رهن کامل", "قابل تبدیل", "اجاره بدون ودیعه", "ودیعه کمتر از")
    val typeTerms = listOf("آپارتمان", "ویلایی", "سوئیت", "دوخوابه", "یک خوابه", "سه خوابه", "نوساز")
    val freshnessTerms = listOf("جدید", "امروز", "فوری")
    /**
     * Title words that mark the noise seen in results: sale ads, guides, shops, other cities. Used as `-intitle:` so a
     * site menu that says "فروش" elsewhere on the page does not hide a real rent ad.
     */
    val negativeTitleTerms = listOf("فروش", "خرید", "مغازه", "مشهد", "بهترین", "راهنمای")
    val listingSites = listOf("divar.ir", "sheypoor.com", "melkradar.com", "kilid.com", "ihome.ir", "melk.ir", "iranfile.ir", "alborzmelk.ir",
        "kilid.com/rent", "divar.ir/s/karaj/rent-residential", "sheypoor.com/s/karaj/house-apartment-for-rent")

    data class Budget(val maxDepositToman: Long?, val maxRentToman: Long?, val fullMortgageToman: Long?)

    fun budgetPhrases(b: Budget): List<String> = buildList {
        b.maxDepositToman?.let { add("ودیعه کمتر از ${millions(it)}") ; add("رهن ${millions(it)}") }
        b.maxRentToman?.let { add("اجاره زیر ${millions(it)}") }
        b.fullMortgageToman?.let { add("رهن کامل زیر ${millions(it)}"); add("رهن کامل ${millions(it)}") }
    }

    fun millions(toman: Long): String = when {
        toman >= 1_000_000_000 && toman % 1_000_000_000 == 0L -> "${toman / 1_000_000_000} میلیارد"
        toman >= 1_000_000 -> "${toman / 1_000_000} میلیون"
        else -> "$toman تومان"
    }

    fun expand(city: String, districts: List<String>, budget: Budget): List<String> {
        val q = LinkedHashSet<String>()
        baseTerms.forEach { q += "$it $city" }
        baseTerms.take(3).forEach { t -> districts.forEach { d -> q += "$t $d $city" } }
        ownerTerms.forEach { q += "اجاره آپارتمان $it $city" }
        financeTerms.forEach { q += "$it $city" }
        typeTerms.forEach { q += "اجاره $it $city" }
        budgetPhrases(budget).forEach { q += "$it $city"; districts.take(6).forEach { d -> q += "$it $d" } }
        freshnessTerms.forEach { q += "آگهی اجاره $it $city" }
        listingSites.take(8).forEach { q += "site:$it اجاره $city" }
        districts.take(6).forEach { d -> q += "site:divar.ir اجاره $d $city" }
        return q.toList()
    }
}
