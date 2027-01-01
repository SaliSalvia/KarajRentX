package ir.karajrent.x.ui.filters

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ir.karajrent.x.ui.ListingFilter

/** Amounts are typed in millions of Toman (what people actually say). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(initial: ListingFilter, districts: List<String>, onApply: (ListingFilter) -> Unit, onDismiss: () -> Unit) {
    var f by remember { mutableStateOf(initial) }
    fun m(v: Long?) = v?.let { (it / 1_000_000).toString() } ?: ""
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Text("فیلتر بودجه و ویژگی‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("سقف ودیعه (میلیون)", m(f.maxDeposit), Modifier.weight(1f)) { f = f.copy(maxDeposit = it?.times(1_000_000)) }
                NumField("سقف اجاره (میلیون)", m(f.maxRent), Modifier.weight(1f)) { f = f.copy(maxRent = it?.times(1_000_000)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("حداقل متراژ", f.minArea?.toString() ?: "", Modifier.weight(1f)) { f = f.copy(minArea = it?.toInt()) }
                NumField("حداقل خواب", f.minBedrooms?.toString() ?: "", Modifier.weight(1f)) { f = f.copy(minBedrooms = it?.toInt()) }
            }
            Spacer(Modifier.height(8.dp))
            Text("محله", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(f.district == null, { f = f.copy(district = null) }, { Text("همه") })
                districts.forEach { d -> FilterChip(f.district == d, { f = f.copy(district = if (f.district == d) null else d) }, { Text(d) }) }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(f.fullMortgageOnly, { f = f.copy(fullMortgageOnly = !f.fullMortgageOnly) }, { Text("فقط رهن کامل") })
                FilterChip(f.parkingOnly, { f = f.copy(parkingOnly = !f.parkingOnly) }, { Text("پارکینگ") })
                FilterChip(f.elevatorOnly, { f = f.copy(elevatorOnly = !f.elevatorOnly) }, { Text("آسانسور") })
                FilterChip(f.favoritesOnly, { f = f.copy(favoritesOnly = !f.favoritesOnly) }, { Text("نشان‌شده‌ها") })
            }
            Spacer(Modifier.height(8.dp))
            Text("مرتب‌سازی", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("NEW" to "جدیدترین", "CHEAP" to "ارزان‌ترین", "QUALITY" to "کامل‌ترین").forEach { (k, l) -> FilterChip(f.sort == k, { f = f.copy(sort = k) }, { Text(l) }) }
            }
            Text("آگهی‌هایی که مبلغ یا ویژگی را ذکر نکرده‌اند حذف نمی‌شوند و «نامشخص» نمایش داده می‌شوند.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { f = ListingFilter() }, modifier = Modifier.weight(1f)) { Text("پاک کردن") }
                Button(onClick = { onApply(f); onDismiss() }, modifier = Modifier.weight(1f)) { Text("اعمال") }
            }
        }
    }
}

@Composable
fun NumField(label: String, value: String, modifier: Modifier = Modifier, onChange: (Long?) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(text, { t -> text = t.filter { it.isDigit() }; onChange(text.toLongOrNull()) }, modifier.padding(vertical = 4.dp),
        label = { Text(label, style = MaterialTheme.typography.bodySmall) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}
