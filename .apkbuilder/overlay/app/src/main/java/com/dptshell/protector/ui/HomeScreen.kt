package com.dptshell.protector.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.dptshell.protector.ProtectEngine
import com.dptshell.protector.ProtectOptions
import com.dptshell.protector.ProtectState
import com.dptshell.protector.Settings
import com.dptshell.protector.util.FileUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(settings: Settings, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { ProtectEngine(context, settings) }
    val state by engine.state.collectAsState()

    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }

    var abiMode by remember { mutableStateOf(AbiMode.ALL) }
    var keepClasses by remember { mutableStateOf(false) }
    var smaller by remember { mutableStateOf(false) }
    var noSign by remember { mutableStateOf(false) }

    val pickFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedUri = uri
            pickedName = FileUtils.displayName(context, uri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("حماية APK") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "إعدادات")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!settings.isConfigured) {
                Card {
                    Column(Modifier.padding(16.dp)) {
                        Text("أكمل إعدادات GitHub أولاً (Token + المستودع) من أيقونة الإعدادات بالأعلى.")
                    }
                }
            }

            OutlinedButton(
                onClick = { pickFileLauncher.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state !is ProtectState.Uploading && state !is ProtectState.Building && state !is ProtectState.Downloading
            ) {
                Text(pickedName ?: "اختر ملف APK أو AAB")
            }

            Text("الأرشيات المستهدفة (ABI)", style = MaterialTheme.typography.titleSmall)
            Column {
                AbiOptionRow("كل الأرشيات (الأكثر توافقاً)", abiMode == AbiMode.ALL) { abiMode = AbiMode.ALL }
                AbiOptionRow("استبعاد x86 / x86_64 (أخف قليلاً)", abiMode == AbiMode.NO_X86) { abiMode = AbiMode.NO_X86 }
                AbiOptionRow("arm64 فقط — الأسرع (يناسب أغلب الهواتف الحديثة)", abiMode == AbiMode.ARM64_ONLY) { abiMode = AbiMode.ARM64_ONLY }
            }
            Text(
                "كل أرشية أقل تعني زمن بناء أقصر على GitHub Actions، لأن الكود الأصلي (native) يُبنى لكل أرشية على حدة.",
                style = MaterialTheme.typography.bodySmall
            )

            Text("خيارات الحماية (اختياري)", style = MaterialTheme.typography.titleSmall)

            OptionRow("الاحتفاظ ببعض الكلاسات بدون حماية (أسرع إقلاع)", keepClasses) { keepClasses = it }
            OptionRow("تقليل الحجم على حساب الأداء", smaller) { smaller = it }
            OptionRow("عدم توقيع الحزمة الناتجة", noSign) { noSign = it }

            Button(
                onClick = {
                    val uri = pickedUri ?: return@Button
                    val options = ProtectOptions(
                        excludeAbi = abiMode.excludeAbi,
                        keepClasses = keepClasses,
                        smaller = smaller,
                        noSign = noSign
                    )
                    scope.launch { engine.run(uri, options) }
                },
                enabled = pickedUri != null && settings.isConfigured &&
                    state !is ProtectState.Uploading && state !is ProtectState.Building && state !is ProtectState.Downloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("ابدأ الحماية")
            }

            ProgressSection(state, onReset = { engine.reset() })
        }
    }
}

/** Maps to dpt.jar's `-e/--exclude-abi` short names: arm, arm64, x86, x86_64. */
private enum class AbiMode(val excludeAbi: String) {
    ALL(""),
    NO_X86("x86,x86_64"),
    ARM64_ONLY("arm,x86,x86_64")
}

@Composable
private fun AbiOptionRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun OptionRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProgressSection(state: ProtectState, onReset: () -> Unit) {
    val context = LocalContext.current
    when (state) {
        is ProtectState.Idle -> {}
        is ProtectState.Uploading -> StatusCard(state.message, showSpinner = true)
        is ProtectState.Building -> StatusCard(state.message, showSpinner = true)
        is ProtectState.Downloading -> StatusCard(state.message, showSpinner = true)
        is ProtectState.Failed -> {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("فشلت العملية", style = MaterialTheme.typography.titleMedium)
                    Text(state.message)
                    TextButton(onClick = onReset) { Text("حسناً") }
                }
            }
        }
        is ProtectState.Done -> {
            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تم بنجاح", style = MaterialTheme.typography.titleMedium)
                    Text(state.file.name)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val uri = FileProvider.getUriForFile(
                                context, "${context.packageName}.fileprovider", state.file
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.android.package-archive")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }) { Text("تثبيت") }

                        OutlinedButton(onClick = {
                            val uri = FileProvider.getUriForFile(
                                context, "${context.packageName}.fileprovider", state.file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/vnd.android.package-archive"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "مشاركة"))
                        }) { Text("مشاركة") }
                    }
                    TextButton(onClick = onReset) { Text("حماية ملف آخر") }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(message: String, showSpinner: Boolean) {
    Card {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showSpinner) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
            Text(message)
        }
    }
}
