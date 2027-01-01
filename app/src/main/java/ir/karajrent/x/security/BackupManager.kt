package ir.karajrent.x.security

import android.content.Context
import android.net.Uri
import ir.karajrent.x.data.database.AppDatabase
import ir.karajrent.x.data.entities.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted backup of listings, sources and price history (PBKDF2-SHA256 + AES-256-GCM).
 * API keys are deliberately NOT included in backups.
 */
class BackupManager(private val context: Context, private val db: AppDatabase) {
    private val magic = "KRX1".toByteArray()

    private fun derive(password: CharArray, salt: ByteArray) =
        SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(password, salt, 600_000, 256)).encoded, "AES")

    suspend fun export(uri: Uri, password: CharArray): Int {
        val listings = db.listings().all()
        val json = JSONObject()
            .put("version", 1)
            .put("listings", JSONArray(listings.map { it.toJson() }))
            .put("sources", JSONArray(db.listings().allSources().map { JSONObject().put("listingId", it.listingId).put("url", it.url).put("domain", it.domain).put("providerId", it.providerId).put("foundAt", it.foundAt) }))
            .put("prices", JSONArray(db.listings().allPrices().map { JSONObject().put("listingId", it.listingId).put("deposit", it.depositToman).put("rent", it.rentMonthlyToman).put("full", it.fullMortgageToman).put("at", it.observedAt) }))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv)) }
        val ct = cipher.doFinal(json.toString().toByteArray())
        val out = context.contentResolver.openOutputStream(uri) ?: run { password.fill('\u0000'); error("cannot open output stream") }
        out.use { it.write(magic); it.write(salt); it.write(iv); it.write(ct) }
        password.fill('\u0000')
        return listings.size
    }

    suspend fun import(uri: Uri, password: CharArray): Int {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: run { password.fill('\u0000'); error("cannot read") }
        try {
            require(bytes.copyOfRange(0, 4).contentEquals(magic)) { "not a KarajRent X backup" }
            val salt = bytes.copyOfRange(4, 20); val iv = bytes.copyOfRange(20, 32)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, derive(password, salt), GCMParameterSpec(128, iv)) }
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(32, bytes.size))))
            val idMap = HashMap<Long, Long>()
            var imported = 0
            val arr = json.getJSONArray("listings")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val existing = db.listings().byCanonical(o.getString("canonicalUrl"))
                if (existing != null) { idMap[o.getLong("id")] = existing.id; continue }
                idMap[o.getLong("id")] = db.listings().insert(o.toListing()); imported++
            }
            val src = json.getJSONArray("sources")
            for (i in 0 until src.length()) { val o = src.getJSONObject(i); val lid = idMap[o.getLong("listingId")] ?: continue
                db.listings().insertSource(ListingSourceEntity(listingId = lid, url = o.getString("url"), domain = o.getString("domain"), providerId = o.getString("providerId"), foundAt = o.getLong("foundAt"))) }
            // Price history was exported since v1.0.0; restore it too (old backups without it still import).
            if (json.has("prices")) {
                val pr = json.getJSONArray("prices")
                for (i in 0 until pr.length()) { val o = pr.getJSONObject(i); val lid = idMap[o.getLong("listingId")] ?: continue
                    db.listings().insertPrice(PriceHistoryEntity(listingId = lid,
                        depositToman = o.l("deposit"), rentMonthlyToman = o.l("rent"), fullMortgageToman = o.l("full"),
                        observedAt = o.optLong("at", System.currentTimeMillis()))) }
            }
            return imported
        } finally {
            password.fill('\u0000')
        }
    }

    private fun Long?.j(): Any = this ?: JSONObject.NULL
    private fun Int?.j(): Any = this ?: JSONObject.NULL
    private fun String?.j(): Any = this ?: JSONObject.NULL
    private fun JSONObject.l(k: String): Long? = if (isNull(k)) null else optLong(k)
    private fun JSONObject.i(k: String): Int? = if (isNull(k)) null else optInt(k)
    private fun JSONObject.s(k: String): String? = if (isNull(k)) null else optString(k)
    private fun JSONObject.t(k: String): Tri = runCatching { Tri.valueOf(getString(k)) }.getOrDefault(Tri.UNKNOWN)

    private fun ListingEntity.toJson() = JSONObject().put("id", id).put("canonicalUrl", canonicalUrl).put("sourceListingId", sourceListingId.j())
        .put("title", title).put("description", description).put("district", district.j()).put("propertyType", propertyType.j())
        .put("areaM2", areaM2.j()).put("bedrooms", bedrooms.j()).put("floor", floor.j()).put("totalFloors", totalFloors.j()).put("buildYear", buildYear.j())
        .put("deposit", depositToman.j()).put("rent", rentMonthlyToman.j()).put("full", fullMortgageToman.j()).put("negotiable", negotiable.name)
        .put("conv", mortgageConversionTerms.j()).put("collType", collateralType.j()).put("collAmount", collateralAmountToman.j()).put("guarantee", guaranteeNotes.j())
        .put("parking", parking.name).put("elevator", elevator.name).put("storage", storage.name).put("terrace", terrace.name)
        .put("heating", heating.j()).put("cooling", cooling.j()).put("renovated", renovated.name).put("imageUrl", imageUrl.j()).put("imageHash", imageHash.j())
        .put("fingerprint", fingerprint).put("quality", qualityScore).put("first", firstSeenAt).put("last", lastSeenAt).put("favorite", favorite).put("posted", postedAt ?: JSONObject.NULL)

    private fun JSONObject.toListing() = ListingEntity(canonicalUrl = getString("canonicalUrl"), sourceListingId = s("sourceListingId"), title = getString("title"),
        description = getString("description"), district = s("district"), propertyType = s("propertyType"), areaM2 = i("areaM2"), bedrooms = i("bedrooms"),
        floor = i("floor"), totalFloors = i("totalFloors"), buildYear = i("buildYear"), depositToman = l("deposit"), rentMonthlyToman = l("rent"),
        fullMortgageToman = l("full"), negotiable = t("negotiable"), mortgageConversionTerms = s("conv"), collateralType = s("collType"),
        collateralAmountToman = l("collAmount"), guaranteeNotes = s("guarantee"), parking = t("parking"), elevator = t("elevator"), storage = t("storage"),
        terrace = t("terrace"), heating = s("heating"), cooling = s("cooling"), renovated = t("renovated"), imageUrl = s("imageUrl"), imageHash = l("imageHash"),
        fingerprint = getString("fingerprint"), qualityScore = optDouble("quality"), firstSeenAt = getLong("first"), lastSeenAt = getLong("last"), favorite = optBoolean("favorite"),
        postedAt = if (has("posted") && !isNull("posted")) getLong("posted") else null)
}
