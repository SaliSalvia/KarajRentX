package ir.karajrent.x.ui.provider_catalog

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.providers.core.HealthStatus
import ir.karajrent.x.providers.core.ProviderHealth
import ir.karajrent.x.security.PrivacyManager
import ir.karajrent.x.ui.common.Fa
import ir.karajrent.x.ui.common.ProviderLogo
import ir.karajrent.x.ui.theme.Bad
import ir.karajrent.x.ui.theme.Ok
import kotlinx.coroutines.launch

/** Only an API key field. No URL, endpoint, header or parameter fields exist anywhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderKeyScreen(providerId: String, existingMasked: String?, onTest: suspend (String) -> ProviderHealth, onDone: () -> Unit, onBack: () -> Unit) {
    val d = ProviderRegistry.get(providerId)
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ProviderHealth?>(null) }

    DisposableEffect(Unit) {
        (ctx as? Activity)?.let { PrivacyManager.secureWindow(it, true) }
        onDispose { (ctx as? Activity)?.let { PrivacyManager.secureWindow(it, false) }; key = "" }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("اتصال ${d.name}") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, "بازگشت") } })
    }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderLogo(d, 56); Spacer(Modifier.width(14.dp))
                Column { Text(d.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(d.taglineFa, style = MaterialTheme.typography.bodyMedium) }
            }
            Spacer(Modifier.height(14.dp))
            AssistChip(onClick = {}, label = { Text("سهمیه رایگان: ${d.freeTierFa}") }, leadingIcon = { Icon(Icons.Default.CardGiftcard, null) })
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(d.keyUrl))) }) {
                Icon(Icons.Default.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text("دریافت کلید از سایت رسمی ${d.name}")
            }
            Spacer(Modifier.height(18.dp))
            existingMasked?.let { Text("کلید فعلی: $it", style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(6.dp)) }
            OutlinedTextField(
                value = key, onValueChange = { key = it.trim(); result = null },
                label = { Text(if (existingMasked != null) "کلید جدید برای ${d.name}" else "کلید API برای ${d.name}") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false),
                trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Default.VisibilityOff else Icons.Default.Visibility, "نمایش کلید") } },
            )
            Text("کلید با Android Keystore رمزگذاری و فقط روی همین گوشی نگهداری می‌شود.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(18.dp))
            Button(onClick = { scope.launch { testing = true; result = onTest(key); testing = false } }, enabled = key.length >= 8 && !testing, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (testing) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary); Spacer(Modifier.width(10.dp)); Text("در حال تست اتصال…") }
                else Text("تست اتصال و افزودن")
            }
            result?.let { r ->
                Spacer(Modifier.height(16.dp))
                val ok = r.status == HealthStatus.HEALTHY || r.status == HealthStatus.RATE_LIMITED
                Card(colors = CardDefaults.cardColors(containerColor = if (ok) Ok.copy(alpha = .1f) else Bad.copy(alpha = .1f))) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline, null, tint = if (ok) Ok else Bad)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (ok) "${d.name} آماده استفاده است" else "اتصال ناموفق بود", fontWeight = FontWeight.Bold)
                            Text(r.messageFa + if (r.latencyMs > 0) " · ${Fa.num(r.latencyMs)} میلی‌ثانیه" else "", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (ok) { Spacer(Modifier.height(12.dp)); FilledTonalButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("ادامه") } }
            }
        }
    }
}
