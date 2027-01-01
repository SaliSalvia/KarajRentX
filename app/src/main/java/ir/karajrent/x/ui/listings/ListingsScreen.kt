package ir.karajrent.x.ui.listings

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.karajrent.x.data.entities.ListingEntity
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.common.EmptyState
import ir.karajrent.x.ui.common.Fa
import ir.karajrent.x.ui.filters.FilterSheet
import ir.karajrent.x.ui.theme.Sand

@Composable
fun ListingsScreen(vm: MainViewModel, openListing: (Long) -> Unit, openDuplicates: () -> Unit, startScan: () -> Unit) {
    val list by vm.listings.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val districts by vm.districts.collectAsStateWithLifecycle()
    val dups by vm.duplicates.collectAsStateWithLifecycle()
    var showFilter by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(filter.text, { vm.setFilter(filter.copy(text = it)) }, Modifier.weight(1f), placeholder = { Text("جست‌وجو در آگهی‌ها") },
                leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { showFilter = true }) { Icon(Icons.Default.Tune, "فیلتر") }
        }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { vm.applyBudgetToFilter() }, label = { Text("بودجه من") }, leadingIcon = { Icon(Icons.Default.Savings, null) })
            if (dups.isNotEmpty()) AssistChip(onClick = openDuplicates, label = { Text("${Fa.num(dups.size)} مورد مشکوک به تکرار") }, leadingIcon = { Icon(Icons.Default.CompareArrows, null) })
        }
        Text("${Fa.num(list.size)} آگهی", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        if (list.isEmpty()) EmptyState("هنوز آگهی‌ای پیدا نشده", "یک اسکن اجرا کنید یا فیلترها را باز کنید.") { Button(onClick = startScan) { Text("شروع اسکن") } }
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { ListingCard(it) { openListing(it.id) } }
        }
    }
    if (showFilter) FilterSheet(filter, districts, { vm.setFilter(it) }, { showFilter = false })
}

@Composable
fun ListingCard(l: ListingEntity, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(l.title.ifBlank { "آگهی اجاره" }, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (l.favorite) Icon(Icons.Default.Star, null, tint = Sand)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (l.fullMortgageToman != null && (l.rentMonthlyToman == null || l.rentMonthlyToman == 0L)) Money("رهن کامل", l.fullMortgageToman)
                else { Money("ودیعه", l.depositToman); Money("اجاره", l.rentMonthlyToman) }
            }
            Spacer(Modifier.height(6.dp))
            Text(listOfNotNull(l.district, l.propertyType, l.areaM2?.let { Fa.num(it) + " متر" }, l.bedrooms?.let { Fa.num(it) + " خواب" },
                l.floor?.let { "طبقه " + Fa.num(it) }).joinToString(" · ").ifEmpty { "جزئیات نامشخص" }, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${Fa.num(l.sourceCount)} منبع · " + (l.postedAt?.let { "انتشار ${Fa.ago(it)}" } ?: "یافته‌شده ${Fa.ago(l.firstSeenAt)}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (l.negotiable == ir.karajrent.x.data.entities.Tri.YES) Text("قابل تبدیل", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun Money(label: String, v: Long?) {
    Column { Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(Fa.toman(v), fontWeight = FontWeight.SemiBold) }
}
