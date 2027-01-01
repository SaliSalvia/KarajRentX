package ir.karajrent.x.ui.benchmark

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

@Composable
fun BenchmarkScreen(vm: MainViewModel) {
    val results by vm.benchmarks.collectAsStateWithLifecycle()
    val running by vm.benchRunning.collectAsStateWithLifecycle()
    val latest = vm.latestBench(results).values.sortedByDescending { it.overallScore }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Real Estate Search Benchmark", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("هر سرویس متصل روی ۷ جست‌وجوی ثابت و واقعی کرج آزمایش می‌شود. نتیجه در انتخاب سه موتور فعال لحاظ می‌شود. هر سرویس حدود ۷ درخواست مصرف می‌کند.",
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            Button(onClick = { vm.runBenchmark() }, enabled = !running, modifier = Modifier.fillMaxWidth()) {
                if (running) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("در حال آزمون…") } else Text("اجرای بنچمارک")
            }
        }
        if (latest.isEmpty() && !running) item { EmptyState("هنوز آزمونی اجرا نشده", "پس از اجرا، رتبه هر سرویس در کشف آگهی‌های کرج اینجا نمایش داده می‌شود.") }
        items(latest, key = { it.providerId }) { b ->
            val d = ProviderRegistry.get(b.providerId)
            Card { Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderLogo(d, 36); Spacer(Modifier.width(10.dp))
                    Text(d.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(Fa.num((b.overallScore * 100).toInt()), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Metric("Unique Discovery · فایل جدید", Fa.num(b.uniqueDiscovery))
                Metric("Persian Relevance · ارتباط با بازار", pct(b.persianRelevance))
                Metric("Source Diversity · دامنه مستقل", Fa.num(b.sourceDiversity))
                Metric("Listing Validity · لینک آگهی", pct(b.listingValidity))
                Metric("Extraction Accuracy · تشخیص قیمت", pct(b.extractionAccuracy))
                Metric("Duplicate Ratio · تکرار", pct(b.duplicateRatio))
                Metric("Cost Efficiency · بازده اعتبار", pct(b.costEfficiency))
                Metric("میانگین زمان پاسخ", Fa.num(b.avgLatencyMs) + " ms")
                Text(Fa.time(b.runAt), style = MaterialTheme.typography.labelSmall)
            } }
        }
    }
}
private fun pct(d: Double) = Fa.num((d * 100).toInt()) + "٪"
@Composable private fun Metric(l: String, v: String) = Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
    Text(l, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); Text(v, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
}
