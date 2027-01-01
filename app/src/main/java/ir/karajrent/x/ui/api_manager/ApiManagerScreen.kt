package ir.karajrent.x.ui.api_manager

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.common.*
import ir.karajrent.x.ui.provider_catalog.ProviderCatalogGrid
import ir.karajrent.x.ui.theme.Bad

@Composable
fun ApiManagerScreen(vm: MainViewModel, openKey: (String) -> Unit) {
    val states by vm.providerStates.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val diag by vm.diag.collectAsStateWithLifecycle()
    var showCatalog by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    val keyed = states.filter { !it.keyless }.sortedWith(compareBy({ when (it.role) { "PRIMARY" -> 0; "FALLBACK" -> 1; else -> 2 } }, { it.slot ?: 9 }))

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("سرویس‌های متصل", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { showCatalog = !showCatalog }) { Icon(Icons.Default.Add, null); Text(if (showCatalog) "بستن" else "افزودن") }
            }
        }
        if (showCatalog) item { Box(Modifier.height(520.dp)) { ProviderCatalogGrid(states.filter { !it.keyless }.map { it.providerId }.toSet(), openKey) } }
        if (keyed.isEmpty() && !showCatalog) item { EmptyState("هنوز سرویسی متصل نیست", "از دکمه افزودن یکی از ۱۰ سرویس داخلی را انتخاب کنید.") }
        items(keyed, key = { it.providerId }) { p ->
            val d = ProviderRegistry.get(p.providerId)
            val u = usage.firstOrNull { it.providerId == p.providerId }
            Card {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProviderLogo(d, 40); Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(p.status); Spacer(Modifier.width(6.dp)); Text(p.statusMessage, style = MaterialTheme.typography.bodySmall) }
                        }
                        AssistChip(onClick = {}, label = { Text(when (p.role) { "PRIMARY" -> "Engine ${Fa.num(p.slot ?: 0)}"; "FALLBACK" -> "پشتیبان"; else -> "غیرفعال" }) })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("کلید: ${vm.masked(p.providerId) ?: "—"} · خانواده ${d.family.titleFa}", style = MaterialTheme.typography.bodySmall)
                    val req = u?.requests ?: 0
                    Text("مصرف این ماه: ${Fa.num(req)} از سقف ${Fa.num(prefs.monthlyRequestCap)} درخواست" +
                        (u?.remainingAuthoritative?.let { " · مانده رسمی: ${Fa.num(it.toLong())}" } ?: " · مانده (تخمینی): ${Fa.num((d.freeCredits - (u?.creditsEstimated ?: 0.0)).toLong().coerceAtLeast(0))}") +
                        " · آگهی یکتا: ${Fa.num(u?.uniqueListings ?: 0)}", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { (req / prefs.monthlyRequestCap.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { vm.retest(p.providerId) }) { Text("تست مجدد") }
                        TextButton(onClick = { openKey(p.providerId) }) { Text("تعویض کلید") }
                        TextButton(onClick = { confirmRemove = p.providerId }) { Text("حذف", color = Bad) }
                    }
                }
            }
        }
        item { SectionTitle("حالت‌های بدون کلید") }
        item {
            Card { Column(Modifier.padding(8.dp)) {
                ListItem(headlineContent = { Text("Jina Reader بدون کلید") }, supportingContent = { Text("خواندن صفحاتی که مستقیم باز نمی‌شوند؛ با محدودیت سرعت") },
                    trailingContent = { Switch(prefs.jinaKeylessReader, { v -> vm.updatePrefs { it.copy(jinaKeylessReader = v) } }) })
            } }
        }
        item { SectionTitle("عیب‌یابی اتصال") }
        item {
            OutlinedButton(onClick = { vm.runDiagnostics() }) { Icon(Icons.Default.NetworkCheck, null); Spacer(Modifier.width(6.dp)); Text("بررسی دسترسی به سرویس‌ها") }
            diag?.let { list -> Column(Modifier.padding(top = 8.dp)) { list.forEach { h ->
                Text("${if (h.reachable) "✓" else "✗"} ${h.name} ${if (h.reachable) "· " + Fa.num(h.ms) + " ms" else "· در دسترس نیست (VPN را بررسی کنید)"}", style = MaterialTheme.typography.bodySmall)
            } } }
        }
    }
    confirmRemove?.let { id ->
        AlertDialog(onDismissRequest = { confirmRemove = null }, confirmButton = { TextButton(onClick = { vm.remove(id); confirmRemove = null }) { Text("حذف کلید", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("انصراف") } },
            title = { Text("حذف ${ProviderRegistry.get(id).name}؟") }, text = { Text("کلید به‌طور کامل از گوشی پاک می‌شود. آگهی‌ها و نتایجی که این سرویس پیدا کرده حفظ می‌شوند.") })
    }
}
