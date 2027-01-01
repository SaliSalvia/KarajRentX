package ir.karajrent.x.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.karajrent.x.provider_catalog.ProviderDescriptor
import ir.karajrent.x.providers.core.HealthStatus
import ir.karajrent.x.ui.theme.Bad
import ir.karajrent.x.ui.theme.Ok
import ir.karajrent.x.ui.theme.Warn

@Composable
fun ProviderLogo(d: ProviderDescriptor, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size / 4).dp)).background(Color(d.brandColor)), contentAlignment = Alignment.Center) {
        Text(d.monogram, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.6).sp)
    }
}

@Composable
fun StatusDot(status: String) {
    val c = when (status) { HealthStatus.HEALTHY.name -> Ok; HealthStatus.RATE_LIMITED.name, HealthStatus.UNREACHABLE.name, HealthStatus.NEEDS_SETUP.name, HealthStatus.UNKNOWN.name -> Warn; else -> Bad }
    Box(Modifier.size(10.dp).clip(CircleShape).background(c))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = modifier.padding(vertical = 8.dp))
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        action?.let { Spacer(Modifier.height(16.dp)); it() }
    }
}
