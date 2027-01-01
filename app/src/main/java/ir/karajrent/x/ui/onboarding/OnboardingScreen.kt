package ir.karajrent.x.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.karajrent.x.ui.common.Fa
import ir.karajrent.x.ui.provider_catalog.ProviderCatalogGrid
import ir.karajrent.x.ui.theme.Teal

@Composable
fun OnboardingScreen(connected: Set<String>, onPick: (String) -> Unit, onFinish: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxWidth().background(Teal).padding(horizontal = 20.dp, vertical = 28.dp)) {
            Text("Welcome to KarajRent X", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.labelLarge)
            Text("راه‌اندازی موتور جست‌وجوی املاک", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("ارائه‌دهنده جست‌وجو را انتخاب و کلید اختصاصی خود را وارد کنید. تا سه موتور هم‌زمان کار می‌کنند و بقیه پشتیبان می‌شوند.",
                color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium)
        }
        Text("انتخاب ارائه‌دهنده · ۱۰ گزینه داخلی", fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp))
        ProviderCatalogGrid(connected, onPick, Modifier.weight(1f).padding(horizontal = 12.dp))
        Surface(shadowElevation = 8.dp) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(if (connected.isEmpty()) "حداقل یک سرویس را متصل کنید" else "${Fa.num(connected.size)} سرویس متصل شد" +
                    if (connected.size < 3) " · برای سه موتور هم‌زمان، ${Fa.num(3 - connected.size)} سرویس دیگر اضافه کنید" else "",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onFinish, enabled = connected.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("شروع") }
            }
        }
    }
}
