package com.dptshell.protector.ui

import android.content.Intent
import android.net.Uri
import java.io.File
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.dptshell.protector.ProtectEngine
import com.dptshell.protector.ProtectOptions
import com.dptshell.protector.ProtectState
import com.dptshell.protector.Settings
import com.dptshell.protector.ui.theme.*
import com.kyant.backdrop.catalog.components.LiquidToggle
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

    val busy = state is ProtectState.Uploading || state is ProtectState.Building || state is ProtectState.Downloading

    // متصفح الملفات المدمج هو الطريقة الوحيدة لاختيار ملف الآن (بدل منتقي النظام)
    var showFileBrowser by remember { mutableStateOf(false) }

    val headerSpace = (LocalConfiguration.current.screenWidthDp * 300 / 1080).dp
    val scrollState = rememberScrollState()
    fun pick() { if (!busy) showFileBrowser = true }

    val page = rememberGraphicsLayer()
    var menuExpanded by remember { mutableStateOf(false) }
    // يختفي المستطيل الضبابي أثناء فتح القائمة حتى لا تتضبب
    val blurAlpha = animateFloatAsState(if (menuExpanded) 0f else 1f, tween(150), label = "topBlur")

    Box(Modifier.fillMaxSize()) {
      // نسجّل محتوى الصفحة كاملاً في طبقة ليعيد المستطيل العلوي رسمه مضبباً
      Box(
          Modifier
              .fillMaxSize()
              .drawWithContent {
                  page.record { this@drawWithContent.drawContent() }
                  drawLayer(page)
              }
              .background(Color.Black)
      ) {
        // الصفحة كلها قطعة واحدة قابلة للتمرير تمتد على كامل الشاشة (تحت شريط الحالة وشريط التنقل)،
        // والعنوان أول عنصر فيها فيصعد مع المحتوى بدل أن يبقى ثابتاً.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // مساحة أزرار القائمة العائمة (+ و ⋯) بالأعلى، ثم العنوان
            Column(Modifier.padding(top = headerSpace)) {
                Text(
                    "حماية APK",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp)
                )
            }

            if (!settings.isConfigured) {
                GroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Default.WarningAmber, IosOrange)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "أكمل إعدادات GitHub أولاً (Token + المستودع) من أيقونة الإعدادات بالأعلى.",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            if (pickedName != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Android, contentDescription = null, tint = IosGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        pickedName ?: "",
                        color = IosSecondaryText,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("الأرشيات المستهدفة (ABI)")
                GroupedCard {
                    SelectableRow(
                        icon = Icons.Default.Devices,
                        iconTint = IosBlue,
                        label = "كل الأرشيات (الأكثر توافقاً)",
                        selected = abiMode == AbiMode.ALL,
                        showDivider = true
                    ) { abiMode = AbiMode.ALL }
                    SelectableRow(
                        icon = Icons.Default.FilterAlt,
                        iconTint = IosPurple,
                        label = "استبعاد x86 / x86_64 (أخف قليلاً)",
                        selected = abiMode == AbiMode.NO_X86,
                        showDivider = true
                    ) { abiMode = AbiMode.NO_X86 }
                    SelectableRow(
                        icon = Icons.Default.Bolt,
                        iconTint = IosCyan,
                        label = "arm64 فقط — الأسرع (يناسب أغلب الهواتف الحديثة)",
                        selected = abiMode == AbiMode.ARM64_ONLY,
                        showDivider = false
                    ) { abiMode = AbiMode.ARM64_ONLY }
                }
                Text(
                    "كل أرشية أقل تعني زمن بناء أقصر على GitHub Actions، لأن الكود الأصلي (native) يُبنى لكل أرشية على حدة.",
                    color = IosSecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("خيارات الحماية (اختياري)")
                GroupedCard {
                    ToggleRow(
                        icon = Icons.Default.Shield,
                        iconTint = IosGreen,
                        label = "الاحتفاظ ببعض الكلاسات بدون حماية (أسرع إقلاع)",
                        checked = keepClasses,
                        showDivider = true
                    ) { keepClasses = it }
                    ToggleRow(
                        icon = Icons.Default.Compress,
                        iconTint = IosOrange,
                        label = "تقليل الحجم على حساب الأداء",
                        checked = smaller,
                        showDivider = true
                    ) { smaller = it }
                    ToggleRow(
                        icon = Icons.Default.NoEncryption,
                        iconTint = IosPink,
                        label = "عدم توقيع الحزمة الناتجة",
                        checked = noSign,
                        showDivider = false
                    ) { noSign = it }
                }
            }

            GlassButton(
                onClick = {
                    val uri = pickedUri ?: return@GlassButton
                    val options = ProtectOptions(
                        excludeAbi = abiMode.excludeAbi,
                        keepClasses = keepClasses,
                        smaller = smaller,
                        noSign = noSign
                    )
                    scope.launch { engine.run(uri, options) }
                },
                enabled = pickedUri != null && settings.isConfigured && !busy,
                tint = IosPurple.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Text("ابدأ الحماية", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }

            ProgressSection(state, onReset = { engine.reset() })

            Spacer(Modifier.navigationBarsPadding().height(12.dp))
        }

        // توهّج زخرفي ثابت أعلى الشاشة فوق المحتوى (لا يتحرك مع التمرير) — نفس توهّج صفحة
        // "Acerca de/About" في HyperSpring (LiveBackground: الضوء العلوي خلف العنوان)
        TopGlowHaze(modifier = Modifier.align(Alignment.TopCenter))

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        // تتحرك أزرار القائمة (+ و ⋯) مع المحتوى بدل أن تبقى ثابتة فوقه، بنفس مقدار التمرير
        Box(
            Modifier
                .fillMaxSize()
                .offset { IntOffset(0, -scrollState.value) }
        ) {
        LiquidMenu(
            top = listOf(
                MenuItem("ملف", Icons.Default.FolderOpen) { pick() },
                MenuItem("إعدادات", Icons.Default.Settings) { onOpenSettings() },
                MenuItem("حماية", Icons.Default.Shield) {
                    val uri = pickedUri
                    if (uri != null && settings.isConfigured && !busy) {
                        val o = ProtectOptions(excludeAbi = abiMode.excludeAbi, keepClasses = keepClasses, smaller = smaller, noSign = noSign)
                        scope.launch { engine.run(uri, o) }
                    }
                }
            ),
            rows = listOf(
                MenuItem("كل الأرشيات", Icons.Default.Devices, abiMode == AbiMode.ALL) { abiMode = AbiMode.ALL },
                MenuItem("بدون x86", Icons.Default.FilterAlt, abiMode == AbiMode.NO_X86) { abiMode = AbiMode.NO_X86 },
                MenuItem("arm64 فقط", Icons.Default.Bolt, abiMode == AbiMode.ARM64_ONLY) { abiMode = AbiMode.ARM64_ONLY },
                MenuItem("إبقاء بعض الكلاسات", Icons.Default.Shield, keepClasses) { keepClasses = !keepClasses },
                MenuItem("تقليل الحجم", Icons.Default.Compress, smaller) { smaller = !smaller },
                MenuItem("بدون توقيع", Icons.Default.NoEncryption, noSign) { noSign = !noSign }
            ),
            danger = MenuItem("إعادة الخيارات", Icons.Default.Delete) {
                abiMode = AbiMode.ALL; keepClasses = false; smaller = false; noSign = false
            },
            onPrimary = { pick() },
            onExpandedChange = { menuExpanded = it }
        )
        }
    }
      }

      TopBlurBar(
          source = page,
          scroll = { scrollState.value },
          alpha = { blurAlpha.value },
          modifier = Modifier.align(Alignment.TopCenter)
      )

      if (showFileBrowser) {
          FileBrowserSheet(
              onPick = { file: File ->
                  pickedUri = Uri.fromFile(file)
                  pickedName = file.name
                  showFileBrowser = false
              },
              onDismiss = { showFileBrowser = false }
          )
      }
    }
}

/** Maps to dpt.jar's `-e/--exclude-abi` short names: arm, arm64, x86, x86_64. */
private enum class AbiMode(val excludeAbi: String) {
    ALL(""),
    NO_X86("x86,x86_64"),
    ARM64_ONLY("arm,x86,x86_64")
}

/**
 * نفس توهّج الضوء العلوي في صفحة "Acerca de/About" من تطبيق HyperSpring
 * (LiveBackground.light، المسمّاة في شيفرتهم «Luz 1: arriba, por detrás del título»): بقعة
 * دائرية ناعمة الحواف (تدرّج شعاعي + Blur). مركزها قريب جداً من حافة الشاشة العلوية ونصف قطرها
 * أكبر من المسافة إلى تلك الحافة، فالجزء الأعلى منها (الأعمق/الأكثر إعتاماً) يقع خارج الشاشة
 * فعلياً ولا نرى إلا الجزء الذي يبدأ معتماً عند الأعلى ثم يتلاشى تدريجياً كلما اتجهنا للأسفل حتى
 * يختفي تماماً - دون أي تلاشٍ من الجانبين (دائرية متمركزة أفقياً) ودون حافة حادة محسوسة
 * (edgeTreatment = Unbounded يترك الـ Blur يتلاشى بحرّية بدل أن يصطدم بحدّ المربّع). ثابتة لا
 * تتحرك مع التمرير، تماماً كخلفية الصفحة في HyperSpring.
 */
@Composable
private fun TopGlowHaze(modifier: Modifier = Modifier) {
    val glowRadius = 230.dp
    // قريب جداً من الحافة العلوية (أسفل شريط الحالة مباشرة) بدل نسبة من ارتفاع الشاشة، حتى يبقى
    // القصّ من الأعلى واضحاً ومتسقاً على كل الأجهزة بغضّ النظر عن ارتفاع الشاشة.
    val centerY = 16.dp
    Box(
        modifier
            .offset(y = centerY - glowRadius)
            .size(glowRadius * 2)
            .blur(64.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
            .background(
                Brush.radialGradient(
                    0f to IosPurple.copy(alpha = 0.55f),
                    0.3f to IosPurple.copy(alpha = 0.38f),
                    0.6f to IosPurple.copy(alpha = 0.20f),
                    0.85f to IosPurple.copy(alpha = 0.08f),
                    1f to Color.Transparent
                )
            )
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = IosSecondaryText,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun GroupedCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(IosRowBg),
        content = content
    )
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.8f), tint))),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = IosDivider,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 55.dp)
    )
}

@Composable
private fun SelectableRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    selected: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon, iconTint)
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = IosBlue)
        }
        if (showDivider) RowDivider()
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    checked: Boolean,
    showDivider: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // المفتاح وحده يغيّر الخيار (ضغط أو سحب)، أما الأيقونة والنص فلا يستجيبان للمس
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(icon, iconTint)
                Spacer(Modifier.width(12.dp))
                Text(
                    label,
                    color = Color.White,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            LiquidToggle(
                selected = { checked },
                onSelect = onCheckedChange,
                backdrop = LocalBackdrop.current,
                dark = true,
                modifier = Modifier.padding(start = 12.dp, end = 14.dp)
            )
        }
        if (showDivider) RowDivider()
    }
}

@Composable
private fun ProgressSection(state: ProtectState, onReset: () -> Unit) {
    val context = LocalContext.current
    when (state) {
        is ProtectState.Idle -> {}
        is ProtectState.Uploading -> StatusCard(state.message, IosBlue, Icons.Default.CloudUpload, showSpinner = true)
        is ProtectState.Building -> StatusCard(state.message, IosOrange, Icons.Default.Build, showSpinner = true)
        is ProtectState.Downloading -> StatusCard(state.message, IosCyan, Icons.Default.CloudDownload, showSpinner = true)
        is ProtectState.Failed -> {
            GroupedCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Default.ErrorOutline, IosPink)
                        Spacer(Modifier.width(12.dp))
                        Text("فشلت العملية", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                    Text(state.message, color = IosSecondaryText, fontSize = 13.sp)
                    TextButton(onClick = onReset) {
                        Text("حسناً", color = IosPurple)
                    }
                }
            }
        }
        is ProtectState.Done -> {
            GroupedCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Default.CheckCircle, IosGreen)
                        Spacer(Modifier.width(12.dp))
                        Text("تم بنجاح", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                    Text(state.file.name, color = IosSecondaryText, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context, "${context.packageName}.fileprovider", state.file
                                )
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "application/vnd.android.package-archive")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = IosPurple, contentColor = Color.White)
                        ) { Text("تثبيت") }

                        OutlinedButton(
                            onClick = {
                                val uri = FileProvider.getUriForFile(
                                    context, "${context.packageName}.fileprovider", state.file
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/vnd.android.package-archive"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "مشاركة"))
                            },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, IosPurple),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = IosPurple)
                        ) { Text("مشاركة") }
                    }
                    TextButton(onClick = onReset) {
                        Text("حماية ملف آخر", color = IosPurple)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(message: String, tint: Color, icon: ImageVector, showSpinner: Boolean) {
    GroupedCard {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showSpinner) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = tint
                )
            } else {
                IconBadge(icon, tint)
            }
            Text(message, color = Color.White, fontSize = 14.sp)
        }
    }
}
