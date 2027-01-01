package ir.karajrent.x.ui.listings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.common.EmptyState
import ir.karajrent.x.ui.common.Fa

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(vm: MainViewModel, openListing: (Long) -> Unit, onBack: () -> Unit) {
    val dups by vm.duplicates.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("بررسی موارد محتمل تکراری") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowForward, "بازگشت") } }) }) { pad ->
        if (dups.isEmpty()) Box(Modifier.padding(pad)) { EmptyState("موردی برای بررسی نیست", "آگهی‌های قطعاً تکراری خودکار ادغام می‌شوند؛ موارد محتمل اینجا می‌آیند.") }
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(dups, key = { it.id }) { d ->
                val a by vm.listing(d.listingA).collectAsStateWithLifecycle(null)
                val b by vm.listing(d.listingB).collectAsStateWithLifecycle(null)
                Card {
                    Column(Modifier.padding(14.dp)) {
                        Text("شباهت ${Fa.num((d.score * 100).toInt())}٪ — ${d.reasons}", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        a?.let { TextButton(onClick = { openListing(it.id) }) { Text("الف: " + it.title, maxLines = 1) } }
                        b?.let { TextButton(onClick = { openListing(it.id) }) { Text("ب: " + it.title, maxLines = 1) } }
                        Text("ممکن است دو واحد جدا در یک ساختمان باشند.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Button(onClick = { vm.resolveDuplicate(d.id, true) }) { Text("یکی هستند، ادغام کن") }
                            OutlinedButton(onClick = { vm.resolveDuplicate(d.id, false) }) { Text("جدا هستند") }
                        }
                    }
                }
            }
        }
    }
}
