package ir.karajrent.x.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.karajrent.x.discovery.DistrictDictionary
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.common.Fa
import ir.karajrent.x.ui.common.SectionTitle
import ir.karajrent.x.ui.filters.NumField
import ir.karajrent.x.ui.theme.Bad
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val p by vm.prefs.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirmWipe by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch { val r = vm.exportBackup(uri, password.toCharArray()); password = ""
            Toast.makeText(ctx, r.fold({ "پشتیبان ${Fa.num(it)} آگهی ذخیره شد" }, { "ذخیره پشتیبان ناموفق بود" }), Toast.LENGTH_LONG).show() }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch { val r = vm.importBackup(uri, password.toCharArray()); password = ""
            Toast.makeText(ctx, r.fold({ "${Fa.num(it)} آگهی بازیابی شد" }, { "رمز اشتباه است یا فایل معتبر نیست" }), Toast.LENGTH_LONG).show() }
    }
    fun m(v: Long?) = v?.let { (it / 1_000_000).toString() } ?: ""

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        SectionTitle("بودجه و نیاز شما")
        Text("برای ساخت جست‌وجوهای هدفمند استفاده می‌شود. مبالغ به میلیون تومان.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("سقف ودیعه", m(p.maxDepositToman), Modifier.weight(1f)) { v -> vm.updatePrefs { it.copy(maxDepositToman = v?.times(1_000_000)) } }
            NumField("سقف اجاره", m(p.maxRentToman), Modifier.weight(1f)) { v -> vm.updatePrefs { it.copy(maxRentToman = v?.times(1_000_000)) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("رهن کامل تا", m(p.fullMortgageToman), Modifier.weight(1f)) { v -> vm.updatePrefs { it.copy(fullMortgageToman = v?.times(1_000_000)) } }
            NumField("حداقل متراژ", p.minAreaM2?.toString() ?: "", Modifier.weight(1f)) { v -> vm.updatePrefs { it.copy(minAreaM2 = v?.toInt()) } }
        }
        Text("محله‌های مورد نظر (خالی = همه)", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DistrictDictionary.canonicalNames.forEach { d ->
                FilterChip(d in p.districts, { vm.updatePrefs { s -> s.copy(districts = if (d in s.districts) s.districts - d else s.districts + d) } }, { Text(d) })
            }
        }

        SectionTitle("اسکن")
        Slider(p.maxQueriesPerEngine.toFloat(), { v -> vm.updatePrefs { it.copy(maxQueriesPerEngine = v.toInt()) } }, valueRange = 5f..60f)
        Text("جست‌وجو برای هر موتور در هر اسکن: ${Fa.num(p.maxQueriesPerEngine)}", style = MaterialTheme.typography.bodySmall)
        Slider(p.maxPagesPerScan.toFloat(), { v -> vm.updatePrefs { it.copy(maxPagesPerScan = v.toInt()) } }, valueRange = 20f..400f)
        Text("حداکثر صفحه دریافتی در هر اسکن: ${Fa.num(p.maxPagesPerScan)}", style = MaterialTheme.typography.bodySmall)
        Slider(p.freshDays.toFloat(), { v -> vm.updatePrefs { it.copy(freshDays = v.toInt()) } }, valueRange = 1f..30f)
        Text("فقط آگهی‌های ${Fa.num(p.freshDays)} روز اخیر (حداکثر ۳۰ روز)", style = MaterialTheme.typography.bodySmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("پنهان کردن آگهی‌های بدون تاریخ انتشار", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Switch(p.requireDate, { v -> vm.updatePrefs { it.copy(requireDate = v) } })
        }
        Text("اسکن خودکار", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "خاموش", 3 to "هر ۳ ساعت", 6 to "هر ۶ ساعت", 12 to "هر ۱۲ ساعت", 24 to "روزانه").forEach { (h, l) ->
                FilterChip(p.autoScanHours == h, { vm.updatePrefs { it.copy(autoScanHours = h) } }, { Text(l) })
            }
        }
        ListItem(headlineContent = { Text("فقط با Wi-Fi") }, trailingContent = { Switch(p.wifiOnly, { v -> vm.updatePrefs { it.copy(wifiOnly = v) } }) })
        ListItem(headlineContent = { Text("رندر صفحات JavaScript با WebView") }, supportingContent = { Text("برای سایت‌هایی که بدون آن محتوا نشان نمی‌دهند") },
            trailingContent = { Switch(p.useWebView, { v -> vm.updatePrefs { it.copy(useWebView = v) } }) })

        SectionTitle("سقف مصرف")
        Slider(p.monthlyRequestCap.toFloat(), { v -> vm.updatePrefs { it.copy(monthlyRequestCap = v.toInt()) } }, valueRange = 20f..3000f)
        Text("حداکثر ${Fa.num(p.monthlyRequestCap)} درخواست در ماه برای هر سرویس. برنامه هرگز از این سقف عبور نمی‌کند و هیچ خرید یا شارژ خودکاری ندارد.",
            style = MaterialTheme.typography.bodySmall)

        SectionTitle("پشتیبان‌گیری رمزگذاری‌شده")
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("رمز پشتیبان (حداقل ۸ نویسه)") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true)
        Text("کلیدهای API هرگز داخل فایل پشتیبان قرار نمی‌گیرند.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            Button(onClick = { exportLauncher.launch("karajrentx-backup.krx") }, enabled = password.length >= 8) { Text("ذخیره پشتیبان") }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }, enabled = password.length >= 8) { Text("بازیابی") }
        }

        SectionTitle("حریم خصوصی")
        Text("همه پردازش‌ها روی گوشی انجام می‌شود. بک‌اند و سرور اختصاصی وجود ندارد. درخواست‌ها مستقیم یا از مسیر VPN سیستم به سرویس‌ها می‌روند.",
            style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { confirmWipe = true }) { Text("حذف همه کلیدها از گوشی", color = Bad) }
        Spacer(Modifier.height(40.dp))
    }
    if (confirmWipe) AlertDialog(onDismissRequest = { confirmWipe = false },
        confirmButton = { TextButton(onClick = { vm.wipeKeys(); confirmWipe = false }) { Text("حذف همه", color = Bad) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("انصراف") } },
        title = { Text("حذف همه کلیدها؟") }, text = { Text("آگهی‌ها و تاریخچه حفظ می‌شوند؛ فقط اتصال سرویس‌ها قطع می‌شود.") })
}
