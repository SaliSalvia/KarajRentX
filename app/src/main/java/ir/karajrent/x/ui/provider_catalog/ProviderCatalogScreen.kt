package ir.karajrent.x.ui.provider_catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.karajrent.x.provider_catalog.ProviderRegistry
import ir.karajrent.x.ui.common.ProviderLogo
import ir.karajrent.x.ui.theme.Ok

/** 10 built-in connections. The user picks by name/logo only. */
@Composable
fun ProviderCatalogGrid(connected: Set<String>, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyVerticalGrid(GridCells.Fixed(2), modifier, contentPadding = PaddingValues(4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(ProviderRegistry.all, key = { it.id }) { d ->
            Card(Modifier.fillMaxWidth().clickable { onPick(d.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Box {
                    Column(Modifier.fillMaxWidth().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ProviderLogo(d)
                        Spacer(Modifier.height(8.dp))
                        Text(d.name, fontWeight = FontWeight.Bold)
                        Text(d.taglineFa, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (d.id in connected) Icon(Icons.Default.CheckCircle, null, tint = Ok, modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                }
            }
        }
    }
}
