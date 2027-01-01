package ir.karajrent.x.discovery

import ir.karajrent.x.intelligence.PersianNormalizer

/**
 * Neighbourhoods of the city of Karaj with spelling variants. First item is the canonical name.
 * Separate municipalities (فردیس، کمالشهر، محمدشهر، ماهدشت) are not listed: results are for Karaj itself.
 */
object DistrictDictionary {
    val districts: List<List<String>> = listOf(
        listOf("عظیمیه", "عظیمه", "azimieh"),
        listOf("گوهردشت", "رجایی شهر", "رجائی شهر", "gohardasht"),
        listOf("مهرشهر", "mehrshahr"),
        listOf("جهانشهر", "جهان شهر"),
        listOf("باغستان"),
        listOf("حصارک"),
        listOf("اسلام آباد", "اسلام‌آباد"),
        listOf("دهقان ویلا", "دهقانویلا"),
        listOf("شاهین ویلا", "شاهینویلا"),
        listOf("کرج نو"),
        listOf("حیدرآباد", "حیدر آباد"),
        listOf("اتابک"),
        listOf("طالقانی"),
        listOf("شهرک بنفشه", "بنفشه"),
        listOf("گلشهر", "گل شهر"),
        listOf("مصباح"),
        listOf("کیانمهر", "کیان مهر"),
        listOf("رسالت"),
        listOf("شهرک اوج", "اوج"),
        listOf("چهارصد دستگاه", "۴۰۰ دستگاه", "400 دستگاه"),
        listOf("هفت تیر", "میدان هفت تیر"),
        listOf("کلاک"),
        listOf("دولت آباد"),
        listOf("شهرک جهازی ها", "جهازی"),
        listOf("مارلیک"),
        listOf("شهرک وحدت"),
        listOf("شهرک ظفر"),
        listOf("آسیاب برجی"),
        listOf("ملکی"),
        listOf("بلوار جمهوری", "جمهوری"),
        listOf("درختی"),
        listOf("شهرک یاس"),
        listOf("شهرک منظریه", "منظریه"),
        listOf("سرحدآباد"),
        listOf("بلوار ارم", "ارم"),
        listOf("شهرک شاهد", "شاهد"),
        listOf("مهرویلا", "مهر ویلا"),
        listOf("حسین آباد", "حسین‌آباد"),
        listOf("شهرک بعثت", "بعثت"),
        listOf("گلدشت"),
        listOf("کوی کارمندان"),
        listOf("شهرک قائمیه", "قائمیه"),
        listOf("شهرک سهروردی"),
        listOf("مهستان"),
        listOf("شهرک مهندسی"),
        listOf("بلوار موذن", "موذن"),
        listOf("شهرک گلستان"),
        listOf("شهرک ولیعصر"),
        listOf("فاز ۴ مهرشهر", "فاز 4 مهرشهر"),
    )

    private val lookup: List<Pair<String, String>> = districts.flatMap { group ->
        group.map { PersianNormalizer.canonicalText(it) to group.first() }
    }.sortedByDescending { it.first.length }

    val canonicalNames: List<String> = districts.map { it.first() }

    fun detect(text: String): String? {
        val t = " " + PersianNormalizer.canonicalText(text) + " "
        return lookup.firstOrNull { (alias, _) -> " $alias " in t || t.contains(" $alias") }?.second
    }
}
