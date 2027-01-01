package ir.karajrent.x.ui.listings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.common.Fa
import ir.karajrent.x.ui.common.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingDetailScreen(vm: MainViewModel, id: Long, onBack: () -> Unit) {
    val l by vm.listing(id).collectAsStateWithLifecycle(null)
    val sources by vm.sources(id).collectAsStateWithLifecycle(emptyList())
    val prices by vm.prices(id).collectAsStateWithLifecycle(emptyList())
    val ctx = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(title = { Text("جزئیات آگهی") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, "بازگشت") } },
            actions = {
                IconButton(onClick = { vm.toggleFavorite(id) }) { Icon(if (l?.favorite == true) Icons.Default.Star else Icons.Default.StarBorder, "نشان کردن") }
                IconButton(onClick = { vm.hide(id); onBack() }) { Icon(Icons.Default.VisibilityOff, "پنهان کردن") }
            })
    }) { pad ->
        val x = l ?: return@Scaffold
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState())) {
            Text(x.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text((x.postedAt?.let { "انتشار آگهی ${Fa.ago(it)} · " } ?: "تاریخ انتشار نامشخص · ") + "اولین مشاهده ${Fa.ago(x.firstSeenAt)} · آخرین مشاهده ${Fa.ago(x.lastSeenAt)}", style = MaterialTheme.typography.bodySmall)
            SectionTitle("اطلاعات مالی")
            Field("ودیعه / پول پیش", Fa.toman(x.depositToman)); Field("اجاره ماهانه", Fa.toman(x.rentMonthlyToman)); Field("رهن کامل", Fa.toman(x.fullMortgageToman))
            Field("قابل تبدیل", Fa.tri(x.negotiable)); x.mortgageConversionTerms?.let { Field("شرایط تبدیل", it) }
            Field("نوع وثیقه", x.collateralType ?: "نامشخص"); x.collateralAmountToman?.let { Field("مبلغ وثیقه", Fa.toman(it)) }; x.guaranteeNotes?.let { Field("توضیحات ضمانت", it) }
            SectionTitle("مشخصات ملک")
            Field("محله", x.district ?: "نامشخص"); Field("نوع", x.propertyType ?: "نامشخص"); Field("متراژ", x.areaM2?.let { Fa.num(it) + " متر" } ?: "نامشخص")
            Field("خواب", x.bedrooms?.let { Fa.num(it) } ?: "نامشخص"); Field("طبقه", x.floor?.let { Fa.num(it) + (x.totalFloors?.let { t -> " از " + Fa.num(t) } ?: "") } ?: "نامشخص")
            Field("سال ساخت", x.buildYear?.let { Fa.num(it) } ?: "نامشخص")
            Field("پارکینگ", Fa.tri(x.parking)); Field("آسانسور", Fa.tri(x.elevator)); Field("انباری", Fa.tri(x.storage)); Field("تراس/بالکن", Fa.tri(x.terrace))
            Field("گرمایش", x.heating ?: "نامشخص"); Field("سرمایش", x.cooling ?: "نامشخص"); Field("بازسازی", Fa.tri(x.renovated))
            if (prices.size > 1) {
                SectionTitle("تاریخچه قیمت")
                prices.forEach { p -> Text("${Fa.time(p.observedAt)} — ودیعه ${Fa.toman(p.depositToman)} · اجاره ${Fa.toman(p.rentMonthlyToman)}", style = MaterialTheme.typography.bodySmall) }
            }
            SectionTitle("منابع اصلی (${Fa.num(sources.size)})")
            sources.forEach { s ->
                ListItem(headlineContent = { Text(s.domain) }, supportingContent = { Text("یافته‌شده با ${ProviderRegistry.find(s.providerId)?.name ?: s.providerId} · ${Fa.ago(s.foundAt)}") },
                    trailingContent = { Icon(Icons.Default.OpenInNew, null) },
                    modifier = Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url))) })
            }
            SectionTitle("متن آگهی")
            Text(x.description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Field(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, Modifier.width(130.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
