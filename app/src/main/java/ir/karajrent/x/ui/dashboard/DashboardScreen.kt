package ir.karajrent.x.ui.dashboard

import androidx.compose.foundation.clickable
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
import ir.karajrent.x.ui.theme.Warn

@Composable
fun DashboardScreen(vm: MainViewModel, openEngines: () -> Unit, openListings: () -> Unit) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    val states by vm.providerStates.collectAsStateWithLifecycle()
    val count by vm.listingCount.collectAsStateWithLifecycle()
    val newToday by vm.newToday.collectAsStateWithLifecycle()
    val pending by vm.pendingQueue.collectAsStateWithLifecycle()
    val raw by vm.rawCount.collectAsStateWithLifecycle()
    val runs by vm.runs.collectAsStateWithLifecycle()
    val net by vm.net.collectAsStateWithLifecycle()
    val primary = states.filter { it.role == "PRIMARY" }.sortedBy { it.slot }
    val fallback = states.filter { it.role == "FALLBACK" }.sortedByDescending { it.qualityScore }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (net.online) Icons.Default.Wifi else Icons.Default.WifiOff, null, tint = if (net.online) MaterialTheme.colorScheme.primary else Warn)
                Spacer(Modifier.width(6.dp))
                Text(when { !net.online -> "بدون اینترنت"; net.vpn -> "متصل از طریق VPN سیستم"; else -> "اتصال مستقیم" }, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("کل آگهی‌های یکتا", Fa.num(count), Modifier.weight(1f).clickable(onClick = openListings))
                StatCard("جدید در ۲۴ ساعت", Fa.num(newToday), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("نتایج خام ذخیره‌شده", Fa.num(raw), Modifier.weight(1f))
                StatCard("صفحات در صف", Fa.num(pending), Modifier.weight(1f))
            }
        }
        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    if (progress.running) {
                        Text(progress.phaseFa, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(progress = { if (progress.queriesTotal == 0) 0f else progress.queriesDone / progress.queriesTotal.toFloat() }, Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("جست‌وجو ${Fa.num(progress.queriesDone)} از ${Fa.num(progress.queriesTotal)} · صفحه ${Fa.num(progress.pagesFetched)} · آگهی جدید ${Fa.num(progress.newListings)}",
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("اسکن بازار اجاره کرج", fontWeight = FontWeight.Bold)
                        Text(if (primary.isEmpty()) "ابتدا یک سرویس جست‌وجو متصل کنید" else "${Fa.num(primary.size)} موتور به‌صورت هم‌زمان جست‌وجو می‌کنند",
                            style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { vm.scanNow() }, enabled = primary.isNotEmpty() || pending > 0, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                            Icon(Icons.Default.TravelExplore, null); Spacer(Modifier.width(8.dp)); Text("شروع اسکن")
                        }
                    }
                }
            }
        }
        item { SectionTitle("Triple Engine Controller") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { slot ->
                    val p = primary.firstOrNull { it.slot == slot }
                    Card(Modifier.weight(1f).clickable(onClick = openEngines)) {
                        Column(Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Engine ${Fa.num(slot)}", style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(6.dp))
                            if (p != null) {
                                val d = ProviderRegistry.get(p.providerId)
                                ProviderLogo(d, 36); Spacer(Modifier.height(4.dp))
                                Text(d.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically) { StatusDot(p.status); Spacer(Modifier.width(4.dp)); Text("Family ${d.family.name}", style = MaterialTheme.typography.labelSmall) }
                            } else Text("خالی", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (fallback.isNotEmpty()) item {
            Text("صف پشتیبان: " + fallback.joinToString(" ← ") { ProviderRegistry.get(it.providerId).name }, style = MaterialTheme.typography.bodySmall)
        }
        if (progress.events.isNotEmpty()) {
            item { SectionTitle("رویدادهای اسکن") }
            items(progress.events.take(8)) { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
        if (runs.isNotEmpty()) {
            item { SectionTitle("اسکن‌های اخیر") }
            items(runs.take(6), key = { it.id }) { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Fa.time(r.startedAt), style = MaterialTheme.typography.bodySmall)
                    Text(when (r.state) { "DONE" -> "پایان"; "RUNNING" -> "در حال اجرا"; "INTERRUPTED" -> "متوقف شد (ادامه در اسکن بعد)"; else -> r.state }, style = MaterialTheme.typography.bodySmall)
                    Text("+${Fa.num(r.newListings)} آگهی", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

